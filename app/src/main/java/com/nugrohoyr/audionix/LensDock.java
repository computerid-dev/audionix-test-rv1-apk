package com.nugrohoyr.audionix;

import android.content.Context;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;

/**
 * Dock Crystal dengan kapsul kaca ("lensa") yang bisa digeser. Sentuh dan seret di atas tab:
 * kapsul membesar seperti tetesan cair, mengikuti jari, lalu menempel ke tab terdekat saat dilepas.
 * Mengetuk tab juga memindahkan kapsul ke tab itu.
 */
public class LensDock extends FrameLayout {
    public interface Listener {
        void onPreview(int index);

        void onSelect(int index);
    }

    private final View lens;
    private int count = 4;
    private int selected = 0;
    private boolean dragging = false;
    private Listener listener;
    private int lastPreview = -2;

    public LensDock(Context c) {
        super(c);
        lens = new View(c);
        addView(lens, new LayoutParams(1, 1));
        setClipChildren(false);
    }

    public void setListener(Listener l) {
        listener = l;
    }

    public void attachContent(View content) {
        addView(content, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
    }

    public View lensView() {
        return lens;
    }

    private float tabWidth() {
        return getWidth() / (float) count;
    }

    private float lensWidth() {
        return Math.max(1f, tabWidth() - Design.dp(getContext(), 8));
    }

    private float lensX(int index) {
        return tabWidth() * index + (tabWidth() - lensWidth()) / 2f;
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (w <= 0 || h <= 0) return;
        LayoutParams lp = (LayoutParams) lens.getLayoutParams();
        lp.width = (int) lensWidth();
        lp.height = h - Design.dp(getContext(), 10);
        lp.leftMargin = 0;
        lp.topMargin = Design.dp(getContext(), 5);
        lens.setLayoutParams(lp);
        lens.setPivotX(lp.width / 2f);
        lens.setPivotY(lp.height / 2f);
        if (lens.getBackground() == null) Design.glass(lens, 999);
        lens.setTranslationX(selected >= 0 ? lensX(selected) : 0f);
        lens.setVisibility(selected >= 0 ? VISIBLE : INVISIBLE);
    }

    /** index -1 menyembunyikan kapsul (mis. saat halaman Pengaturan). */
    public void setSelected(int index, boolean animate) {
        selected = index;
        if (getWidth() <= 0) return;
        if (index < 0) {
            lens.setVisibility(INVISIBLE);
            return;
        }
        lens.setVisibility(VISIBLE);
        if (dragging) return;
        if (animate) {
            lens.animate().translationX(lensX(index)).setDuration(320)
                    .setInterpolator(new OvershootInterpolator(1.1f)).start();
        } else {
            lens.setTranslationX(lensX(index));
        }
    }

    private int indexAt(float x) {
        int i = (int) (x / tabWidth());
        return Math.max(0, Math.min(count - 1, i));
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent ev) {
        return true;
    }

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                dragging = true;
                getParent().requestDisallowInterceptTouchEvent(true);
                lens.setVisibility(VISIBLE);
                lens.animate().cancel();
                lens.animate().scaleX(1.22f).scaleY(1.12f).setDuration(140)
                        .setInterpolator(new DecelerateInterpolator()).start();
                moveLens(ev.getX());
                return true;
            case MotionEvent.ACTION_MOVE:
                moveLens(ev.getX());
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                dragging = false;
                int idx = indexAt(ev.getX());
                lens.animate().cancel();
                lens.animate().translationX(lensX(idx)).scaleX(1f).scaleY(1f).setDuration(340)
                        .setInterpolator(new OvershootInterpolator(1.2f)).start();
                selected = idx;
                lastPreview = -2;
                if (ev.getActionMasked() == MotionEvent.ACTION_UP && listener != null) listener.onSelect(idx);
                return true;
            default:
                return true;
        }
    }

    private void moveLens(float x) {
        float half = lensWidth() / 2f;
        float cx = Math.max(half, Math.min(getWidth() - half, x));
        lens.setTranslationX(cx - half);
        int idx = indexAt(x);
        if (idx != lastPreview) {
            lastPreview = idx;
            if (listener != null) listener.onPreview(idx);
        }
    }
}
