package com.ninuna.losttales.client.window;

import com.ninuna.losttales.client.motion.MotionIds;
import com.ninuna.losttales.client.motion.Motions;
import com.ninuna.losttales.gui.style.LostTalesUiHitBox;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class StackFade {
    static final float STEP = 0.125F;
    static final float LEAST = 0.5F;

    private Map<Object, Float> shares = new HashMap<Object, Float>();
    private long lastNanos;

    static float strengthUnder(int over) {
        return Math.max(LEAST, 1.0F - STEP * Math.max(0, over));
    }

    static int[] overlapsInFront(List<LostTalesUiHitBox> boxes) {
        int[] over = new int[boxes.size()];
        for (int index = 0; index < boxes.size(); index++) {
            LostTalesUiHitBox box = boxes.get(index);
            if (box == null) {
                continue;
            }
            for (int front = index + 1; front < boxes.size(); front++) {
                LostTalesUiHitBox other = boxes.get(front);
                if (other != null && overlap(box, other)) {
                    over[index]++;
                }
            }
        }
        return over;
    }

    private static boolean overlap(LostTalesUiHitBox one, LostTalesUiHitBox other) {
        return one.left < other.right() && other.left < one.right()
                && one.top < other.bottom() && other.top < one.bottom();
    }

    void advance(List<?> keys, List<LostTalesUiHitBox> boxes, Object pointed,
                 long nowNanos) {
        int[] over = overlapsInFront(boxes);
        double elapsed = this.lastNanos == 0L ? 0.0D
                : Math.max(0L, nowNanos - this.lastNanos) / 1.0E9D;
        this.lastNanos = nowNanos;
        Map<Object, Float> next = new HashMap<Object, Float>();
        for (int index = 0; index < keys.size(); index++) {
            float target = keys.get(index).equals(pointed) ? 1.0F
                    : strengthUnder(over[index]);
            Float current = this.shares.get(keys.get(index));
            next.put(keys.get(index), current == null ? target
                    : (float)Motions.follow(MotionIds.WINDOW_STACK_FADE,
                            current.floatValue(), target, elapsed));
        }
        this.shares = next;
    }

    float shareOf(Object key) {
        Float share = this.shares.get(key);
        return share == null ? 1.0F : share.floatValue();
    }
}
