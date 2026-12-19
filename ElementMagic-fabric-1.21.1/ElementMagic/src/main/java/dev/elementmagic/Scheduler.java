package dev.elementmagic;

import java.util.ArrayList;
import java.util.List;

/** Hệ thống tác vụ chạy theo tick (cho chiêu thức kéo dài). */
public final class Scheduler {
    public interface Task {
        /** @return true nếu đã xong. */
        boolean tick();
    }

    private static final List<Task> TASKS = new ArrayList<>();
    private static final List<Task> PENDING = new ArrayList<>();

    public static void add(Task t) {
        PENDING.add(t);
    }

    public static void tick() {
        TASKS.addAll(PENDING);
        PENDING.clear();
        TASKS.removeIf(t -> {
            try {
                return t.tick();
            } catch (Throwable e) {
                e.printStackTrace();
                return true;
            }
        });
    }

    public static void clear() {
        TASKS.clear();
        PENDING.clear();
    }
}
