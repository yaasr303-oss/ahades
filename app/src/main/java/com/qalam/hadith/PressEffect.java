package com.qalam.hadith;

import android.annotation.SuppressLint;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;

/** تأثير انكماش ثم ارتداد مرن عند اللمس، على طريقة واجهات iOS. */
public final class PressEffect implements View.OnTouchListener {

    private final float pressedScale;

    private PressEffect(float pressedScale) {
        this.pressedScale = pressedScale;
    }

    public static void apply(View view) {
        apply(view, 0.92f);
    }

    public static void apply(View view, float pressedScale) {
        view.setOnTouchListener(new PressEffect(pressedScale));
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouch(View v, MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                v.animate().scaleX(pressedScale).scaleY(pressedScale)
                        .setDuration(90).setInterpolator(new DecelerateInterpolator()).start();
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                v.animate().scaleX(1f).scaleY(1f)
                        .setDuration(380).setInterpolator(new OvershootInterpolator(3f)).start();
                break;
            default:
                break;
        }
        return false;
    }
}
