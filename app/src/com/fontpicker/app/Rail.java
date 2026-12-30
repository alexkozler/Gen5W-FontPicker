package com.fontpicker.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.view.View;

/** The pages, down the left edge: a drawn icon, in a pill when it is the page shown, and its name. */
final class Rail extends View {
    interface Listener {
        void page(int i);
    }

    static final int BROWSE = 0, MINE = 1, USB = 2;

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG), t = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private final String[] names;
    private final Listener listener;
    private final float d;
    private final Typeface plain, bold;
    private int selected, pressed = -1;
    /** Something waits for the restart. */
    private boolean dot;

    Rail(Context c, Listener l) {
        super(c);
        listener = l;
        names = new String[] {c.getString(R.string.rail_browse), c.getString(R.string.rail_mine), c.getString(R.string.rail_usb)};
        d = Ui.dp(c, 100) / 100f;
        setBackgroundColor(Ui.RAIL);
        t.setTextAlign(Paint.Align.CENTER);
        plain = Ui.text(c, 16, 0, false).getTypeface(); // what is drawn here has no theme to take it from
        bold = Typeface.create(plain, Typeface.BOLD);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
    }

    void select(int i) {
        selected = i;
        invalidate();
    }

    void dot(boolean on) {
        if (dot == on) return;
        dot = on;
        invalidate();
    }

    private float top(int i) {
        return (12 + 92 * i) * d;
    }

    @Override
    protected void onDraw(Canvas c) {
        float x = getWidth() / 2f;
        for (int i = 0; i < names.length; i++) {
            float y = top(i) + 26 * d;
            boolean on = i == selected;
            if (on || i == pressed) {
                r.set(x - 32 * d, y - 21 * d, x + 32 * d, y + 21 * d);
                p.setStyle(Paint.Style.FILL);
                p.setColor(on ? Ui.PRIMARY_CONTAINER : Ui.SURFACE_HI);
                c.drawRoundRect(r, 21 * d, 21 * d, p);
            }
            icon(c, i, x, y, on ? Ui.ON_PRIMARY_CONTAINER : Ui.ON_SURFACE_VAR);
            if (i == MINE && dot) {
                p.setStyle(Paint.Style.FILL);
                p.setColor(Ui.SECONDARY);
                c.drawCircle(x + 22 * d, y - 14 * d, 5 * d, p);
            }
            t.setTypeface(on ? bold : plain);
            t.setColor(on ? Ui.ON_SURFACE : Ui.ON_SURFACE_VAR);
            t.setTextSize(15.5f * d);
            float w = t.measureText(names[i]), room = getWidth() - 6 * d;
            if (w > room) t.setTextSize(15.5f * d * room / w);
            c.drawText(names[i], x, y + 42 * d, t);
        }
    }

    private void icon(Canvas c, int i, float x, float y, int color) {
        p.setColor(color);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2.4f * d);
        if (i == BROWSE) { // a lens
            c.drawCircle(x - 2.5f * d, y - 2.5f * d, 8.5f * d, p);
            c.drawLine(x + 4 * d, y + 4 * d, x + 11 * d, y + 11 * d, p);
        } else if (i == USB) { // a drive, plug up
            r.set(x - 8 * d, y - 3 * d, x + 8 * d, y + 13 * d);
            c.drawRoundRect(r, 3 * d, 3 * d, p);
            c.drawLine(x - 5 * d, y - 3 * d, x - 5 * d, y - 12 * d, p);
            c.drawLine(x - 5 * d, y - 12 * d, x + 5 * d, y - 12 * d, p);
            c.drawLine(x + 5 * d, y - 12 * d, x + 5 * d, y - 3 * d, p);
            c.drawPoint(x - 1.8f * d, y - 7.5f * d, p);
            c.drawPoint(x + 1.8f * d, y - 7.5f * d, p);
        } else { // a letter on a page
            r.set(x - 10 * d, y - 12 * d, x + 10 * d, y + 12 * d);
            c.drawRoundRect(r, 4 * d, 4 * d, p);
            c.drawLine(x - 4.5f * d, y + 6 * d, x, y - 6 * d, p);
            c.drawLine(x, y - 6 * d, x + 4.5f * d, y + 6 * d, p);
            c.drawLine(x - 2.6f * d, y + 1.8f * d, x + 2.6f * d, y + 1.8f * d, p);
        }
    }

    private int hit(float y) {
        for (int i = 0; i < names.length; i++) if (y >= top(i) && y < top(i + 1)) return i;
        return -1;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        int a = e.getActionMasked(), was = pressed;
        if (a == MotionEvent.ACTION_DOWN) pressed = hit(e.getY());
        else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) pressed = -1;
        if (a == MotionEvent.ACTION_UP && was >= 0 && was == hit(e.getY())) listener.page(was);
        if (pressed != was) invalidate();
        return true;
    }
}
