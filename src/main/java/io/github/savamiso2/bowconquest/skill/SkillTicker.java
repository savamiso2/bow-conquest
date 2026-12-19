package io.github.savamiso2.bowconquest.skill;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;

/** スキルの持続効果をまとめて回す。試合が終わると全部止まる。 */
public final class SkillTicker {
    private static final class Running {
        final int period, duration;
        final IntConsumer step;
        final Runnable end;
        int age;

        Running(int period, int duration, IntConsumer step, Runnable end) {
            this.period = Math.max(1, period);
            this.duration = duration;
            this.step = step;
            this.end = end;
        }
    }

    private final List<Running> running = new ArrayList<>();
    private final List<Running> pending = new ArrayList<>();

    /** 毎 period tick に step(経過tick) を呼び、duration tick を過ぎたら end を呼んで止まる。 */
    public void repeat(int period, int duration, IntConsumer step, Runnable end) {
        pending.add(new Running(period, duration, step, end));
    }

    public void later(int ticks, Runnable r) {
        pending.add(new Running(1, ticks, t -> {}, r));
    }

    public void tick() {
        running.addAll(pending);
        pending.clear();
        running.removeIf(r -> {
            if (r.age > r.duration) {
                if (r.end != null) r.end.run();
                return true;
            }
            if (r.age % r.period == 0) r.step.accept(r.age);
            r.age++;
            return false;
        });
    }

    public void clear() {
        running.clear();
        pending.clear();
    }
}
