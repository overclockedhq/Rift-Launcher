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
                            for (Task t : snapshot()) writeLine(out, t.toLine());
                            writeLine(out, "END");
                        } catch (Exception e) {
                            // Fix #3: a failed snapshot is an
                            // error, never an empty task list.
                            // The client treats ERR as "no
                            // evidence"; an empty END-terminated
                            // reply read as "task absent" and
                            // folded live sessions.
                            System.err.println("snapshot error: " + e);
                            writeLine(out, "ERR snapshot " + e.getClass().getSimpleName());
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
        try {
            Object info = call(tm, "getFocusedRootTaskInfo", new Class<?>[0]);
            if (info != null) return intField(info, "taskId", "id");
        } catch (Exception ignored) { }
        return -1;
    }

    private static List<Task> snapshot() throws Exception {
        List<Task> out = new ArrayList<>();
        Object tm = taskManager();
        int focusedId = focusedTaskId(tm);
        Object tasksObj = call(tm, "getTasks", new Class<?>[]{int.class}, 100);
        if (!(tasksObj instanceof List)) {
            throw new IllegalStateException("getTasks returned " + tasksObj);
        }
        for (Object info : (List<?>) tasksObj) {
            Task t = new Task();
            t.id = intField(info, "taskId", "id");
            t.displayId = intField(info, "displayId");
            t.numActivities = intField(info, "numActivities");
            t.basePkg = componentField(info, "baseActivity", true);
            t.baseClass = componentField(info, "baseActivity", false);
            t.topClass = componentField(info, "topActivity", false);
            t.focused = t.id == focusedId;
            out.add(t);
        }
        if (focusedId < 0 && !out.isEmpty()) out.get(0).focused = true;
        return out;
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
                    System.err.println("focus error: " + e2);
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
