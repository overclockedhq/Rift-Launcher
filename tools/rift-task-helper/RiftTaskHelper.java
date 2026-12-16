package com.overclocked.launcher.helper;

import android.net.LocalServerSocket;
import android.net.LocalSocket;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Rift Resume Tier 1 root helper. Runs as root via app_process
 * (launched through AYN/Retroid's PServerBinder or AYANEO xsu,
 * only with the user's Settings consent). It exposes the real
 * Android task list to Rift over an abstract LocalSocket and
 * brings a task forward the way Recents does
 * (IActivityTaskManager.setFocusedTask) — never an activity
 * intent, so a suspended emulator game surfaces exactly where
 * the user left it.
 *
 * Protocol (one command per line, AUTH first):
 *   AUTH <token>            -> OK | ERR
 *   PING                    -> PONG
 *   SNAPSHOT                -> TASK lines, then END
 *   FOCUS <id> <top|->      -> OK | MISMATCH <top> | NOTFOUND
 *   WATCH                   -> EVENT lines as tasks change
 *   QUIT                    -> BYE (helper exits)
 *
 * TASK <id> <displayId> <numActivities> <focused 0/1> <basePkg|-> <baseClass|-> <topClass|->
 * EVENT TASK_REMOVED <id> | EVENT TOP <id> <class|-> | EVENT FOCUS <id>
 *
 * Liveness is snapshot-diff polling (500 ms): ITaskStackListener
 * cannot be implemented without bytecode generation for its
 * Stub, and a 500 ms diff of the ground-truth task list gives
 * the same facts with bounded latency.
 */
public final class RiftTaskHelper {

    private static String token;
    private static final List<OutputStreamWriter> watchers = new CopyOnWriteArrayList<>();

    public static void main(String[] args) throws Exception {
        if (args.length < 2) {
            System.err.println("usage: RiftTaskHelper <socketName> <tokenFile>");
            return;
        }
        String socketName = args[0];
        token = new String(Files.readAllBytes(new File(args[1]).toPath()), StandardCharsets.UTF_8).trim();
        System.out.println("RiftTaskHelper starting on " + socketName);

        Thread watcher = new Thread(RiftTaskHelper::watchLoop, "rift-task-watch");
        watcher.setDaemon(true);
        watcher.start();

        LocalServerSocket server = new LocalServerSocket(socketName);
        while (true) {
            LocalSocket client = server.accept();
            Thread t = new Thread(() -> handle(client), "rift-task-client");
            t.setDaemon(true);
            t.start();
        }
    }

    private static void handle(LocalSocket client) {
        OutputStreamWriter out = null;
        try {
            BufferedReader in = new BufferedReader(
                    new InputStreamReader(client.getInputStream(), StandardCharsets.UTF_8));
            out = new OutputStreamWriter(client.getOutputStream(), StandardCharsets.UTF_8);
            String auth = in.readLine();
            if (auth == null || !auth.equals("AUTH " + token)) {
                writeLine(out, "ERR");
                client.close();
                return;
            }
            writeLine(out, "OK");
            String line;
            while ((line = in.readLine()) != null) {
                String[] parts = line.trim().split("\\s+");
                if (parts.length == 0) continue;
                switch (parts[0]) {
                    case "PING":
                        writeLine(out, "PONG");
                        break;
                    case "SNAPSHOT":
                        try {
                            SnapshotResult result = snapshotWithRoute();
                            for (Task t : result.tasks) writeLine(out, t.toLine());
                            // Fix #4: name the route that produced
                            // this snapshot so the client's
                            // diagnostics prove which path works
                            // on this device.
                            writeLine(out, "ROUTE " + result.route);
                            writeLine(out, "END");
                        } catch (Exception e) {
                            // Fix #3: a failed snapshot is an
                            // error, never an empty task list.
                            // The client treats ERR as "no
                            // evidence"; an empty END-terminated
                            // reply read as "task absent" and
                            // folded live sessions. Fix #4: the
                            // ERR names the failing reflective
                            // method (Chris's Odin threw
                            // NoSuchMethodException on
                            // getTasks(int), removed in
                            // Android 12) so the readout shows
                            // exactly which call is missing.
                            System.err.println("snapshot error: " + e);
                            writeLine(out, "ERR snapshot " + describeError(e));
                        }
                        break;
                    case "FOCUS":
                        writeLine(out, focus(parts));
                        break;
                    case "WATCH":
                        watchers.add(out);
                        // Hold the connection open; events are pushed.
                        while (in.readLine() != null) {
                            // WATCH connections take no further commands.
                        }
                        watchers.remove(out);
                        return;
                    case "QUIT":
                        writeLine(out, "BYE");
                        System.out.println("RiftTaskHelper quitting");
                        System.exit(0);
                        return;
                    default:
                        writeLine(out, "ERR unknown");
                        break;
                }
            }
        } catch (Exception e) {
            System.err.println("client error: " + e);
        } finally {
            if (out != null) watchers.remove(out);
            try { client.close(); } catch (Exception ignored) { }
        }
    }

    private static synchronized void writeLine(OutputStreamWriter out, String line) throws Exception {
        out.write(line);
        out.write("\n");
        out.flush();
    }

    private static void broadcast(String line) {
        for (OutputStreamWriter w : watchers) {
            try {
                writeLine(w, line);
            } catch (Exception e) {
                watchers.remove(w);
            }
        }
    }

    // ---- task snapshot via IActivityTaskManager reflection ----

    private static final class Task {
        int id;
        int displayId;
        int numActivities;
        boolean focused;
        String basePkg;
        String baseClass;
        String topClass;

        String toLine() {
            return "TASK " + id + " " + displayId + " " + numActivities + " " + (focused ? 1 : 0)
                    + " " + orDash(basePkg) + " " + orDash(baseClass) + " " + orDash(topClass);
        }

        private static String orDash(String s) {
            return s == null ? "-" : s;
        }
    }

    private static Object taskManager() throws Exception {
        Class<?> atm = Class.forName("android.app.ActivityTaskManager");
        Method getService = atm.getMethod("getService");
        return getService.invoke(null);
    }

    private static Object call(Object target, String method, Class<?>[] types, Object... args)
            throws Exception {
        Method m = target.getClass().getMethod(method, types);
        return m.invoke(target, args);
    }

    private static int intField(Object o, String... names) {
        for (String name : names) {
            try {
                Field f = findField(o.getClass(), name);
                if (f != null) return f.getInt(o);
            } catch (Exception ignored) { }
        }
        return 0;
    }

    private static String componentField(Object o, String name, boolean pkg) {
        try {
            Field f = findField(o.getClass(), name);
            if (f == null) return null;
            Object component = f.get(o);
            if (component == null) return null;
            Method m = component.getClass().getMethod(pkg ? "getPackageName" : "getClassName");
            Object v = m.invoke(component);
            return v == null ? null : v.toString();
        } catch (Exception e) {
            return null;
        }
    }

    private static Field findField(Class<?> cls, String name) {
        Class<?> c = cls;
        while (c != null) {
            try {
                Field f = c.getDeclaredField(name);
                f.setAccessible(true);
                return f;
            } catch (NoSuchFieldException e) {
                c = c.getSuperclass();
            }
        }
        return null;
    }

    private static int focusedTaskId(Object tm) {
        // Fix #4: try both focused-root-task signatures; the
        // no-arg form was replaced by a displayId form on
        // newer Android, and a swallowed NoSuchMethodException
        // here silently marked task[0] focused.
        try {
            Object info = call(tm, "getFocusedRootTaskInfo", new Class<?>[0]);
            if (info != null) return intField(info, "taskId", "id");
        } catch (Exception ignored) { }
        try {
            Object info = call(tm, "getFocusedRootTaskInfo", new Class<?>[]{int.class}, 0);
            if (info != null) return intField(info, "taskId", "id");
        } catch (Exception ignored) { }
        return -1;
    }

    /** One snapshot plus the route that produced it (fix #4). */
    private static final class SnapshotResult {
        final List<Task> tasks;
        final String route;

        SnapshotResult(List<Task> tasks, String route) {
            this.tasks = tasks;
            this.route = route;
        }
    }

    /** "NoSuchMethodException:getTasks(int)" — the failing call, named. */
    private static String describeError(Exception e) {
        Throwable cause = e;
        while (cause.getCause() != null && cause.getCause() != cause) {
            cause = cause.getCause();
        }
        String detail = cause.getMessage();
        return cause.getClass().getSimpleName()
                + (detail == null || detail.isEmpty() ? "" : ":" + detail.replaceAll("\\s+", "_"));
    }

    /**
     * Fix #4 snapshot: try every known IActivityTaskManager
     * task-list signature in order, then fall back to parsing
     * `dumpsys activity recents` (the helper runs as root, so
     * dumpsys always answers). Chris's Dec 15 diagnostics
     * showed the old single getTasks(int) call throwing
     * NoSuchMethodException on the Odin — that signature was
     * removed in Android 12 — which made every Tier 1 read
     * INVALID. A snapshot must essentially never be INVALID
     * again: if reflection fails entirely, dumpsys still
     * returns the real task list.
     */
    private static SnapshotResult snapshotWithRoute() throws Exception {
        Exception reflectError = null;
        try {
            return new SnapshotResult(snapshotReflect(), "reflect");
        } catch (Exception e) {
            reflectError = e;
            System.err.println("reflect snapshot failed, trying dumpsys: " + e);
        }
        try {
            List<Task> tasks = snapshotDumpsys();
            if (!tasks.isEmpty()) return new SnapshotResult(tasks, "dumpsys");
        } catch (Exception e) {
            System.err.println("dumpsys snapshot failed: " + e);
        }
        throw reflectError;
    }

    private static List<Task> snapshot() throws Exception {
        return snapshotWithRoute().tasks;
    }

    private static List<Task> snapshotReflect() throws Exception {
        List<Task> out = new ArrayList<>();
        Object tm = taskManager();
        int focusedId = focusedTaskId(tm);
        Object tasksObj = null;
        Exception lastError = null;
        // Android 12+ signature first, then the pre-12 form,
        // then recents/all-root-task variants. Each attempt
        // that misses records its method name so the final
        // error names the exact call this device lacks.
        String[][] attempts = {
                {"getTasks", "int,boolean,boolean,int"},
                {"getTasks", "int"},
                {"getRecentTasks", "int,int,int"},
                {"getAllRootTaskInfos", ""},
        };
        for (String[] attempt : attempts) {
            try {
                tasksObj = callTaskList(tm, attempt[0], attempt[1]);
                if (tasksObj instanceof List) break;
                lastError = new IllegalStateException(
                        attempt[0] + "(" + attempt[1] + ") returned " + tasksObj);
                tasksObj = null;
            } catch (Exception e) {
                lastError = new NoSuchMethodException(attempt[0] + "(" + attempt[1] + ")");
                lastError.initCause(e);
            }
        }
        if (!(tasksObj instanceof List)) {
            throw lastError != null ? lastError
                    : new IllegalStateException("no task-list method answered");
        }
        for (Object info : (List<?>) tasksObj) {
            Task t = new Task();
            t.id = intField(info, "taskId", "id");
            t.displayId = intField(info, "displayId");
            t.numActivities = intField(info, "numActivities");
            t.basePkg = componentField(info, "baseActivity", true);
            t.baseClass = componentField(info, "baseActivity", false);
            t.topClass = componentField(info, "topActivity", false);
            if (t.topClass == null) t.topClass = componentField(info, "topActivity", false);
            t.focused = t.id == focusedId;
            out.add(t);
        }
        if (focusedId < 0 && !out.isEmpty()) out.get(0).focused = true;
        return out;
    }

    private static Object callTaskList(Object tm, String method, String signature)
            throws Exception {
        switch (signature) {
            case "int,boolean,boolean,int":
                return call(tm, method,
                        new Class<?>[]{int.class, boolean.class, boolean.class, int.class},
                        100, false, false, 0);
            case "int,int,int":
                return call(tm, method,
                        new Class<?>[]{int.class, int.class, int.class}, 100, 0, 0);
            case "int":
                return call(tm, method, new Class<?>[]{int.class}, 100);
            default:
                return call(tm, method, new Class<?>[0]);
        }
    }

    // ---- dumpsys fallback (fix #4) ----

    private static final java.util.regex.Pattern TASK_HEADER =
            java.util.regex.Pattern.compile("Recent #\\d+:\\s*Task\\{[^}]*#(\\d+)");
    private static final java.util.regex.Pattern TASK_AFFINITY =
            java.util.regex.Pattern.compile("\\bA=\\d+:([A-Za-z0-9_.]+)");
    private static final java.util.regex.Pattern TOP_ACTIVITY =
            java.util.regex.Pattern.compile("(?:mTopActivity|topActivity)=ComponentInfo\\{([^}/]+)/([^}]+)\\}");
    private static final java.util.regex.Pattern INTENT_COMPONENT =
            java.util.regex.Pattern.compile("\\bcmp=([A-Za-z0-9_.]+)/([A-Za-z0-9_.$]+)");
    private static final java.util.regex.Pattern RESUMED_ACTIVITY =
            java.util.regex.Pattern.compile("(?:mResumedActivity|topResumedActivity)[:=]");

    private static List<Task> snapshotDumpsys() throws Exception {
        Process process = new ProcessBuilder("/system/bin/dumpsys", "activity", "recents")
                .redirectErrorStream(true)
                .start();
        StringBuilder dump = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                dump.append(line).append('\n');
            }
        }
        process.waitFor();
        return parseDumpsysRecents(dump.toString());
    }

    /** Parse `dumpsys activity recents` text into tasks. Mirrors the client's tested parser. */
    static List<Task> parseDumpsysRecents(String dump) {
        List<Task> out = new ArrayList<>();
        Task current = null;
        for (String raw : dump.split("\n")) {
            String line = raw.trim();
            java.util.regex.Matcher header = TASK_HEADER.matcher(line);
            if (header.find()) {
                if (current != null) out.add(current);
                current = new Task();
                current.id = Integer.parseInt(header.group(1));
                java.util.regex.Matcher affinity = TASK_AFFINITY.matcher(line);
                if (affinity.find()) current.basePkg = affinity.group(1);
                continue;
            }
            if (current == null) continue;
            java.util.regex.Matcher top = TOP_ACTIVITY.matcher(line);
            if (top.find()) {
                if (current.basePkg == null) current.basePkg = top.group(1);
                current.topClass = expandClass(top.group(1), top.group(2));
            }
            if (current.baseClass == null) {
                java.util.regex.Matcher intent = INTENT_COMPONENT.matcher(line);
                if (intent.find()) {
                    if (current.basePkg == null) current.basePkg = intent.group(1);
                    current.baseClass = expandClass(intent.group(1), intent.group(2));
                }
            }
            if (RESUMED_ACTIVITY.matcher(line).find() && !line.contains("null")) {
                current.focused = true;
            }
            if (line.startsWith("Activities=[")) {
                int count = 0;
                int idx = line.indexOf("ActivityRecord{");
                while (idx >= 0) {
                    count++;
                    idx = line.indexOf("ActivityRecord{", idx + 1);
                }
                current.numActivities = count;
            }
        }
        if (current != null) out.add(current);
        return out;
    }

    private static String expandClass(String pkg, String cls) {
        return cls.startsWith(".") ? pkg + cls : cls;
    }

    private static String focus(String[] parts) {
        try {
            int taskId = Integer.parseInt(parts[1]);
            String expectedTop = parts.length > 2 ? parts[2] : "-";
            Task target = null;
            for (Task t : snapshot()) {
                if (t.id == taskId) { target = t; break; }
            }
            if (target == null) return "NOTFOUND";
            if (!"-".equals(expectedTop) && !expectedTop.equals(target.topClass)) {
                return "MISMATCH " + (target.topClass == null ? "-" : target.topClass);
            }
            Object tm = taskManager();
            boolean focused = false;
            try {
                call(tm, "setFocusedTask", new Class<?>[]{int.class}, taskId);
                focused = true;
            } catch (Exception e) {
                try {
                    call(tm, "setFocusedRootTask", new Class<?>[]{int.class}, taskId);
                    focused = true;
                } catch (Exception e2) {
                    // Fix #4: last resort — the Recents
                    // operation itself, IActivityManager
                    // .moveTaskToFront, for devices whose
                    // task-manager focus calls are missing.
                    try {
                        Class<?> am = Class.forName("android.app.ActivityManager");
                        Object iam = am.getMethod("getService").invoke(null);
                        call(iam, "moveTaskToFront",
                                new Class<?>[]{int.class, int.class, android.os.Bundle.class},
                                taskId, 0, null);
                        focused = true;
                    } catch (Exception e3) {
                        System.err.println("focus error: " + e3);
                    }
                }
            }
            if (!focused) return "ERR focus";
            // setFocusedTask is asynchronous: poll the
            // snapshot for up to ~600 ms before judging.
            // #113 checked once after 150 ms, which could
            // read the pre-focus state and report MISMATCH
            // for a focus that was still landing.
            for (int i = 0; i < 6; i++) {
                Thread.sleep(100);
                for (Task t : snapshot()) {
                    if (t.focused && t.id == taskId) return "OK";
                }
            }
            for (Task t : snapshot()) {
                if (t.focused) {
                    return "MISMATCH " + (t.topClass == null ? "-" : t.topClass);
                }
            }
            return "MISMATCH -";
        } catch (Exception e) {
            System.err.println("focus error: " + e);
            return "ERR " + e.getClass().getSimpleName();
        }
    }

    // ---- watch: snapshot diff every 500 ms ----

    private static void watchLoop() {
        Map<Integer, String> lastTops = new HashMap<>();
        int lastFocused = -1;
        boolean first = true;
        while (true) {
            try {
                Thread.sleep(500);
                List<Task> tasks;
                try {
                    tasks = snapshot();
                } catch (Exception e) {
                    // Fix #3: a failed snapshot must not diff
                    // as "every task removed". Skip this beat
                    // and keep the last known task set.
                    System.err.println("watch snapshot error: " + e);
                    continue;
                }
                Set<Integer> ids = new HashSet<>();
                int focused = -1;
                for (Task t : tasks) {
                    ids.add(t.id);
                    if (t.focused) focused = t.id;
                    if (!first) {
                        String prevTop = lastTops.get(t.id);
                        if (prevTop != null && !prevTop.equals(t.topClass == null ? "-" : t.topClass)) {
                            broadcast("EVENT TOP " + t.id + " " + (t.topClass == null ? "-" : t.topClass));
                        }
                    }
                    lastTops.put(t.id, t.topClass == null ? "-" : t.topClass);
                }
                if (!first) {
                    for (Integer id : new HashSet<>(lastTops.keySet())) {
                        if (!ids.contains(id)) {
                            broadcast("EVENT TASK_REMOVED " + id);
                            lastTops.remove(id);
                        }
                    }
                    if (focused != lastFocused && focused >= 0) {
                        broadcast("EVENT FOCUS " + focused);
                    }
                }
                lastFocused = focused;
                first = false;
            } catch (Exception e) {
                System.err.println("watch error: " + e);
            }
        }
    }
}
