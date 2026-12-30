package com.fontpicker.app;

import android.content.Context;
import android.graphics.Color;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/** A question over the page, with Cancel and one other answer. text: what there is to know before, "" for nothing. */
final class Ask extends FrameLayout {
    Ask(Context c, CharSequence title, CharSequence text, int yes, Runnable onYes) {
        super(c);
        setBackgroundColor(Color.argb(150, 0, 0, 0));
        LinearLayout card = Ui.column(c), buttons = Ui.row(c);
        card.setBackground(Ui.round(Ui.SURFACE_HI, Ui.dp(c, 24)));
        card.setPadding(Ui.dp(c, 24), Ui.dp(c, 22), Ui.dp(c, 16), Ui.dp(c, 14));
        card.setClickable(true);
        TextView t = Ui.text(c, 24, Ui.ON_SURFACE, true), b = Ui.text(c, 18, Ui.ON_SURFACE_VAR, false);
        t.setText(title);
        b.setText(text);
        b.setLineSpacing(0, 1.15f);
        b.setPadding(0, Ui.dp(c, 14), Ui.dp(c, 8), Ui.dp(c, 18));
        t.setPadding(0, 0, Ui.dp(c, 8), text.length() == 0 ? Ui.dp(c, 18) : 0);
        card.addView(t);
        if (text.length() > 0) card.addView(b);
        TextView no = Ui.button(c, Ui.PLAIN, v -> close()), ok = Ui.button(c, yes == R.string.delete ? Ui.RED : Ui.FILLED, v -> {
            close();
            onYes.run();
        });
        no.setText(R.string.cancel);
        ok.setText(yes);
        buttons.setGravity(Gravity.RIGHT);
        buttons.addView(no);
        buttons.addView(ok, Ui.at(c, LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, 0, 8, 0));
        card.addView(buttons);
        addView(card, new LayoutParams(Ui.wdp(c, 600), LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        setOnClickListener(v -> close());
        setAlpha(0);
        animate().alpha(1).setDuration(150);
    }

    void close() {
        if (getParent() != null) ((FrameLayout) getParent()).removeView(this);
    }
}
