package com.fontpicker.app;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.InsetDrawable;
import android.net.ConnectivityManager;
import android.os.Bundle;
import android.os.SystemClock;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewGroup.LayoutParams;
import android.view.animation.LinearInterpolator;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.AbsListView;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** A list of fonts on the left (all there are, the ones on this unit, or on a USB drive), the one picked on the right. */
public class MainActivity extends Activity {
    private static final int MATCH = LayoutParams.MATCH_PARENT, WRAP = LayoutParams.WRAP_CONTENT;
    /** The height of the title's line, in dp. */
    private static final int HEAD = 46;
    /** The chips after "Suggested": what the catalog calls them. */
    private static final String[] KINDS = {null, "sans-serif", "serif", "display", "handwriting", "monospace"};
    private static final int[] KIND_NAMES = {R.string.suggested, R.string.sans, R.string.serif, R.string.display, R.string.hand, R.string.mono};

    private Font factory;
    private Mine mine;
    private Names names;

    private FrameLayout root;
    private Rail rail;
    private TextView title, count, empty, retry;
    private EditText search;
    private View chipRow;
    private final TextView[] chips = new TextView[KINDS.length];
    private ListView list;
    private final Rows rows = new Rows();
    private final Paint rule = new Paint();
    /** The row at the top, since when, and which way the list went last. */
    private int top;
    private long topAt;
    private boolean up;
    /** Turns the spinners, all of them, while there are any in view. */
    private final ValueAnimator turn = ValueAnimator.ofInt(0, 10000);
    /** When a name last came in, or was asked for by the owner's doing. */
    private long newsAt;

    private TextView name, about, note, status, act, delete;
    private final TextView[] sample = new TextView[4];
    private View samples, right;

    private int page = Rail.BROWSE, kind;
    private List<Font> catalog = new ArrayList<>();
    private boolean fetching;
    private String listError;
    /** Null until it is read. */
    private Mine.State state;
    private Usb.State usb;
    private Job job;

    /** The font shown, and it in its own letters once they are here. */
    private Font picked;
    private Mine.Item shown;
    /** What is being done with it (the button says so), and what went wrong last. */
    private int busy;
    private String error;

    /** Without internet Android takes half a minute to say so. */
    private final Runnable slow = () -> {
        if (fetching && page == Rail.BROWSE) empty.setText(R.string.slow);
        if (busy == R.string.loading_font || busy == R.string.downloading) say(status, getString(R.string.slow));
    };

    private final BroadcastReceiver network = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) {
            if (i.getBooleanExtra(ConnectivityManager.EXTRA_NO_CONNECTIVITY, false) || isInitialStickyBroadcast()) return;
            if (listError != null) fetchList();
            else wantNames(true);
            if (picked != null && shown == null && busy == 0) look();
        }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        factory = new Font("\t" + getString(R.string.factory) + "\t\t\t400,700\t");
        mine = new Mine(getApplicationContext(), factory);
        names = new Names(new Names.Got() {
            @Override
            public void name(Font f, Typeface t) {
                if (t != null) newsAt = SystemClock.uptimeMillis();
                for (int i = 0; i < list.getChildCount(); i++) {
                    Row r = (Row) list.getChildAt(i);
                    if (r.font.id.equals(f.id)) r.letters();
                }
                spin();
            }

            @Override
            public void gone(List<Font> fonts) {
                drop(fonts);
            }
        });
        turn.setDuration(900);
        turn.setRepeatCount(ValueAnimator.INFINITE);
        turn.setInterpolator(new LinearInterpolator());
        turn.addUpdateListener(a -> {
            boolean any = false, late = late();
            for (int i = 0; i < list.getChildCount(); i++) {
                Row r = (Row) list.getChildAt(i);
                if (late) r.letters();
                any |= r.turn((Integer) a.getAnimatedValue());
            }
            if (!any) a.cancel();
        });
        root = new FrameLayout(this);
        root.setBackgroundColor(Ui.BG);
        LinearLayout all = new LinearLayout(this);
        rail = new Rail(this, this::page);
        all.addView(rail, new LinearLayout.LayoutParams(Math.max(Ui.dp(this, 84), Ui.wdp(this, 100)), MATCH));
        LinearLayout main = Ui.column(this), cards = new LinearLayout(this);
        main.setPadding(0, 0, Ui.wdp(this, 20), Ui.dp(this, 14));
        main.addView(head(), Ui.at(this, MATCH, Ui.dp(this, HEAD), 0, 0, 10));
        // the font needs about 440 dp, on a wide screen the rest is the list's
        cards.addView(left(), Ui.at(this, 0, MATCH, Ui.narrow(this) ? 1.1f : 1.5f, 0, 0));
        cards.addView(right = right(), Ui.at(this, 0, MATCH, 1, 16, 0));
        main.setClipChildren(false); // (it goes up beside the title where there is no search)
        main.addView(cards, Ui.at(this, MATCH, 0, 1, 0, 8));
        all.addView(main, Ui.at(this, 0, MATCH, 1, 20, 0));
        root.addView(all);
        setContentView(root);
        page(Rail.BROWSE);
        Work.IO.execute(() -> {
            List<Font> kept = Catalog.kept(this);
            boolean old = kept.isEmpty() || Catalog.old(this);
            Work.main(() -> {
                catalog = kept;
                fill();
                if (old) fetchList();
            });
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        spin();
        registerReceiver(network, new IntentFilter(ConnectivityManager.CONNECTIVITY_ACTION));
        Work.IO.execute(this::read);
        Usb.watch(this::drives);
        drives();
    }

    @Override
    protected void onPause() {
        Usb.watch(null);
        unregisterReceiver(network);
        turn.cancel();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        root.removeCallbacks(slow);
        if (job != null) job.stopWatching();
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        View top = root.getChildAt(root.getChildCount() - 1);
        if (top instanceof Ask) ((Ask) top).close();
        else super.onBackPressed();
    }

    // ---- the screen ----

    private View head() {
        LinearLayout head = Ui.row(this);
        title = Ui.text(this, 24, Ui.ON_SURFACE, true);
        count = Ui.text(this, 16, Ui.ON_SURFACE_VAR, false);
        search = new EditText(this);
        search.setHint(R.string.search);
        search.setHintTextColor(Ui.ON_SURFACE_VAR);
        search.setTextColor(Ui.ON_SURFACE);
        search.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        search.setSingleLine(true);
        search.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        search.setImeOptions(EditorInfo.IME_ACTION_SEARCH | EditorInfo.IME_FLAG_NO_FULLSCREEN | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        search.setBackground(Ui.outlined(Ui.SURFACE, Ui.OUTLINE, Ui.dp(this, 1.5f), Ui.dp(this, 21)));
        search.setPadding(Ui.dp(this, 18), 0, Ui.dp(this, 18), 0);
        search.setOnEditorActionListener((v, id, e) -> {
            hideKeyboard();
            return true;
        });
        search.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}

            @Override
            public void onTextChanged(CharSequence s, int a, int b, int c) {}

            @Override
            public void afterTextChanged(Editable s) {
                fill();
            }
        });
        head.addView(title);
        head.addView(count, Ui.at(this, WRAP, WRAP, 0, 14, 3));
        head.addView(search, Ui.at(this, 0, Ui.dp(this, 42), 1, 24, 0));
        return head;
    }

    private View left() {
        LinearLayout l = Ui.column(this), kinds = Ui.row(this);
        for (int i = 0; i < KINDS.length; i++) {
            int k = i;
            chips[i] = Ui.chip(this, v -> {
                kind = k;
                if (search.length() > 0) search.setText("");
                else fill();
                hideKeyboard();
            });
            chips[i].setText(KIND_NAMES[i]);
            kinds.addView(chips[i], Ui.at(this, WRAP, WRAP, 0, i == 0 ? 0 : 8, 0));
        }
        HorizontalScrollView h = new HorizontalScrollView(this);
        h.setHorizontalScrollBarEnabled(false);
        h.addView(kinds);
        chipRow = h;
        LinearLayout.LayoutParams below = Ui.at(this, MATCH, WRAP, 0, 0, 0);
        below.bottomMargin = Ui.dp(this, 10); // (its own: without the chips the list begins where they do)
        l.addView(h, below);

        FrameLayout card = new FrameLayout(this);
        card.setBackground(Ui.round(Ui.SURFACE, Ui.dp(this, 16)));
        int pad = Ui.dp(this, 8);
        card.setPadding(pad, pad, pad, pad);
        list = new ListView(this);
        list.setDivider(null);
        list.setSelector(android.R.color.transparent);
        list.setCacheColorHint(0);
        list.setOverScrollMode(View.OVER_SCROLL_NEVER);
        list.setAdapter(rows);
        list.setOnItemClickListener((p, v, i, id) -> {
            hideKeyboard();
            pick(rows.fonts.get(i));
        });
        list.setOnScrollListener(new AbsListView.OnScrollListener() {
            @Override
            public void onScrollStateChanged(AbsListView v, int s) {
                if (s == SCROLL_STATE_IDLE) wantNames(true);
            }

            @Override
            public void onScroll(AbsListView v, int first, int visible, int total) {
                int rows = Math.abs(first - top);
                if (rows == 0) return;
                long now = SystemClock.uptimeMillis();
                boolean slow = now - topAt > 60 * rows; // names that only fly by are not worth asking for
                up = first < top;
                top = first;
                topAt = now;
                if (slow) wantNames(false);
                spin();
            }
        });
        card.addView(list);
        LinearLayout none = Ui.column(this);
        none.setGravity(Gravity.CENTER_HORIZONTAL);
        empty = Ui.text(this, 18, Ui.ON_SURFACE_VAR, false);
        empty.setGravity(Gravity.CENTER);
        retry = Ui.button(this, Ui.OUTLINED, v -> fetchList());
        retry.setText(R.string.retry);
        none.addView(empty);
        none.addView(retry, Ui.at(this, WRAP, WRAP, 0, 0, 16));
        card.addView(none, new FrameLayout.LayoutParams(MATCH, WRAP, Gravity.CENTER));
        l.addView(card, Ui.at(this, MATCH, 0, 1, 0, 0));
        return l;
    }

    private View right() {
        LinearLayout l = Ui.column(this), text = Ui.column(this), buttons = Ui.row(this);
        l.setBackground(Ui.round(Ui.SURFACE, Ui.dp(this, 16)));
        l.setPadding(Ui.wdp(this, 22), Ui.dp(this, 12), Ui.wdp(this, 22), Ui.dp(this, 16));
        name = line(28, Ui.ON_SURFACE);
        name.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 9));
        about = Ui.text(this, 15, Ui.ON_SURFACE_VAR, false);
        l.addView(name);
        l.addView(about, Ui.at(this, WRAP, WRAP, 0, 0, -3));
        View rule = new View(this);
        rule.setBackgroundColor(Ui.OUTLINE);
        l.addView(rule, Ui.at(this, MATCH, Ui.dp(this, 1), 0, 0, 12));
        int[] texts = {R.string.sample_title, R.string.sample_big, R.string.sample_text, R.string.sample_digits};
        float[] sizes = {24, 34, 18, 18};
        for (int i = 0; i < texts.length; i++) {
            sample[i] = line(sizes[i], Ui.ON_SURFACE);
            sample[i].setText(texts[i]);
            text.addView(sample[i], Ui.at(this, MATCH, WRAP, 0, 0, i == 0 ? 0 : 4));
        }
        samples = text;
        l.addView(text, Ui.at(this, MATCH, 0, 1, 0, 10)); // (gives way to what is said below it, and the buttons do not)
        note = Ui.text(this, 15, Ui.SECONDARY, false);
        l.addView(note, Ui.at(this, MATCH, WRAP, 0, 0, 8));
        status = Ui.text(this, 17, Ui.ON_SURFACE_VAR, false);
        l.addView(status, Ui.at(this, MATCH, WRAP, 0, 0, 8));
        act = Ui.button(this, Ui.FILLED, v -> act());
        delete = Ui.button(this, Ui.RED, v -> delete());
        if (Ui.narrow(this)) delete.setCompoundDrawables(Ui.bin(this, Ui.ON_RED), null, null, null);
        else delete.setText(R.string.delete);
        delete.setContentDescription(getString(R.string.delete));
        LinearLayout.LayoutParams first = Ui.at(this, WRAP, WRAP, 0, 0, 0);
        first.rightMargin = Ui.wdp(this, 12);
        buttons.addView(act, first);
        buttons.addView(delete);
        l.addView(buttons, Ui.at(this, MATCH, Ui.dp(this, 46), 0, 0, 12));
        return l;
    }

    private TextView line(float sp, int color) {
        TextView t = Ui.text(this, sp, color, false);
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        t.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 4)); // (some fonts draw past the line they ask for)
        return t;
    }

    private void hideKeyboard() {
        search.clearFocus();
        ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(search.getWindowToken(), 0);
    }

    // ---- the list ----

    private void page(int p) {
        page = p;
        rail.select(p);
        title.setText(p == Rail.BROWSE ? R.string.browse : p == Rail.MINE ? R.string.mine : R.string.usb);
        chipRow.setVisibility(p == Rail.BROWSE ? View.VISIBLE : View.GONE);
        search.setVisibility(p == Rail.BROWSE ? View.VISIBLE : View.GONE);
        ((LinearLayout.LayoutParams) right.getLayoutParams()).topMargin = p == Rail.BROWSE ? 0 : -Ui.dp(this, HEAD + 8);
        right.requestLayout();
        hideKeyboard();
        fill();
        follow();
    }

    /** What is picked is somewhere: in My Fonts one of those, at first the chosen one, and nothing that was on a drive that is out. */
    private void follow() {
        if (busy == R.string.downloading || busy == R.string.setting || state == null || here() != null) return;
        if (page == Rail.MINE) {
            for (Mine.Item i : state.items) if (i.md5.equals(state.next)) pick(i.font);
        } else if (picked != null && !picked.isGoogles()) {
            int i = usb == null ? -1 : usb.fonts.indexOf(picked);
            picked = i < 0 ? null : usb.fonts.get(i); // (with the place its files have now)
            if (i >= 0) return;
            shown = null;
            busy = 0;
            error = null;
            show();
            rows.notifyDataSetChanged();
        }
    }

    /** A USB drive came or went, or may have. */
    private void drives() {
        Work.IO.execute(() -> {
            Usb.State got = Usb.read();
            Work.main(() -> {
                usb = got;
                if (page == Rail.USB) fill();
                follow();
            });
        });
    }

    private void fill() {
        List<Font> f = new ArrayList<>();
        String q = search.getText().toString().trim().toLowerCase(Locale.US);
        if (page == Rail.MINE) {
            if (state != null) for (Mine.Item i : state.items) f.add(i.font);
        } else if (page == Rail.USB) {
            if (usb != null) f.addAll(usb.fonts);
        } else if (!q.isEmpty()) {
            int first = 0; // those that begin with it come before the others
            for (Font x : catalog) {
                String n = x.family.toLowerCase(Locale.US);
                if (n.startsWith(q)) f.add(first++, x);
                else if (n.contains(q)) f.add(x);
            }
        } else if (kind == 0) {
            Map<String, Font> by = new HashMap<>();
            for (Font x : catalog) by.put(x.family, x);
            for (String s : getResources().getStringArray(R.array.suggested_fonts)) if (by.containsKey(s)) f.add(by.get(s));
        } else {
            for (Font x : catalog) if (x.category.equals(KINDS[kind])) f.add(x);
        }
        boolean same = f.equals(rows.fonts);
        rows.fonts = f;
        rows.notifyDataSetChanged();
        if (!same) list.setSelection(0);
        for (int i = 0; i < chips.length; i++) Ui.pick(chips[i], q.isEmpty() && i == kind);
        if (page == Rail.MINE) count.setText(state == null ? "" : getString(R.string.mine_sub, state.items.size() - 1, Mine.MAX));
        else {
            int n = page == Rail.USB ? f.size() : catalog.size();
            count.setText(n == 0 ? "" : getString(R.string.browse_sub, n));
        }
        boolean failed = page == Rail.BROWSE && catalog.isEmpty() && listError != null;
        ((View) empty.getParent()).setVisibility(f.isEmpty() && page != Rail.MINE ? View.VISIBLE : View.GONE);
        if (page == Rail.USB) empty.setText(usb == null ? "" : getString(usb.drive ? R.string.usb_empty : R.string.usb_none));
        else empty.setText(failed ? listError : getString(catalog.isEmpty() ? R.string.loading_list : R.string.none_found));
        retry.setVisibility(failed ? View.VISIBLE : View.GONE);
        list.post(() -> wantNames(true));
    }

    private void fetchList() {
        if (fetching) return;
        fetching = true;
        listError = null;
        fill();
        sayIfSlow();
        Work.NET.execute(() -> {
            List<Font> got = null;
            String why = null;
            try {
                got = Catalog.fetch(this);
            } catch (IOException e) {
                why = Net.why(this, e);
            }
            List<Font> fonts = got;
            String err = why;
            Work.main(() -> {
                fetching = false;
                listError = err;
                if (fonts != null) catalog = fonts;
                fill();
            });
        });
    }

    private void sayIfSlow() {
        root.removeCallbacks(slow);
        root.postDelayed(slow, 8000);
    }

    /** The names in view, then the ones the list is moving to: whole tens of them, so that they are asked for together. */
    private void wantNames(boolean again) {
        List<Font> all = rows.fonts;
        int from = list.getFirstVisiblePosition(), to = Math.min(all.size(), from + list.getChildCount());
        from = Math.min(from, to);
        List<Font> want = new ArrayList<>(all.subList(from, to));
        if (up) for (int i = from - 1; i >= Math.max(0, (from / 10 - 1) * 10); i--) want.add(all.get(i));
        else want.addAll(all.subList(to, Math.min(all.size(), (to / 10 + 2) * 10)));
        if (again) newsAt = SystemClock.uptimeMillis();
        names.want(want, again);
        if (again) for (int i = 0; i < list.getChildCount(); i++) ((Row) list.getChildAt(i)).letters();
        spin();
    }

    /** No internet, or as good as none: Android can take a minute to say so. */
    private boolean late() {
        return SystemClock.uptimeMillis() - newsAt > 10000;
    }

    private void spin() {
        if (!turn.isStarted()) turn.start(); // (it ends by itself when nothing waits)
    }

    /** Takes fonts off the list, which stays where it is. */
    private void drop(List<Font> fonts) {
        int first = list.getFirstVisiblePosition(), above = 0;
        View v = list.getChildAt(0);
        for (Font f : fonts) {
            catalog.remove(f);
            int i = page == Rail.BROWSE ? rows.fonts.indexOf(f) : -1;
            if (i < 0) continue;
            rows.fonts.remove(i);
            if (i < first - above) above++;
        }
        rows.notifyDataSetChanged();
        if (above > 0) list.setSelectionFromTop(first - above, v.getTop());
        if (page == Rail.BROWSE) count.setText(getString(R.string.browse_sub, catalog.size()));
    }

    private final class Row extends LinearLayout {
        final TextView name = line(22, Ui.ON_SURFACE), tag = line(14, Ui.ON_SURFACE_VAR);
        final Drawable spinner = getResources().getDrawable(R.drawable.spinner);
        private final Typeface plain = name.getTypeface();
        private final Drawable back;
        Font font;
        private boolean waits, apart;

        Row() {
            super(MainActivity.this);
            setGravity(Gravity.CENTER_VERTICAL);
            float r = Ui.dp(getContext(), 10);
            back = Ui.states(Ui.round(0, r), Ui.round(Ui.SURFACE_HI, r), Ui.round(Ui.PRIMARY_CONTAINER, r), null);
            setBackground(back);
            setPadding(Ui.wdp(getContext(), 14), 0, Ui.wdp(getContext(), 14), 0);
            setLayoutParams(new AbsListView.LayoutParams(MATCH, Ui.dp(getContext(), 54)));
            int s = Ui.dp(getContext(), 18);
            spinner.setBounds(0, 0, s, s);
            name.setCompoundDrawablePadding(Ui.dp(getContext(), 12));
            FrameLayout f = new FrameLayout(getContext()); // the name is as wide as it is: the spinner comes right after it
            f.addView(name, new FrameLayout.LayoutParams(WRAP, WRAP));
            addView(f, Ui.at(getContext(), 0, WRAP, 1, 0, 0));
            addView(tag, Ui.at(getContext(), WRAP, WRAP, 0, 12, 0));
        }

        void show(Font f) {
            font = f;
            apart(f == factory && rows.fonts.size() > 1);
            name.setText(f.family);
            letters();
            setActivated(picked != null && f.id.equals(picked.id)); // (a list sets "selected" itself)
            Mine.Item i = state == null ? null : state.find(f);
            boolean next = i != null && i.md5.equals(state.next), now = i != null && i.md5.equals(state.now);
            int here = page == Rail.MINE ? 0 : page == Rail.USB ? R.string.mine : R.string.tag_here;
            int t = i == null ? 0 : now ? R.string.tag_now : next ? R.string.tag_next : here;
            tag.setText(t == 0 ? "" : getString(t));
            tag.setTextColor(now ? Ui.OK : next ? Ui.SECONDARY : Ui.ON_SURFACE_VAR);
        }

        /** The factory's, with a line between it and the others. */
        private void apart(boolean on) {
            if (apart == on) return;
            apart = on;
            int below = on ? Ui.dp(getContext(), 16) : 0;
            setBackground(on ? new InsetDrawable(back, 0, 0, 0, below) : back);
            setPadding(Ui.wdp(getContext(), 14), 0, Ui.wdp(getContext(), 14), below);
            getLayoutParams().height = Ui.dp(getContext(), 54) + below;
        }

        @Override
        protected void dispatchDraw(Canvas c) {
            super.dispatchDraw(c);
            if (!apart) return;
            rule.setColor(Ui.OUTLINE);
            float y = getHeight() - Ui.dp(getContext(), 8);
            c.drawRect(getPaddingLeft(), y, getWidth() - getPaddingRight(), y + Ui.dp(getContext(), 1), rule);
        }

        /** The name in its own font, or grey: with the spinner while that is on its way, without when it cannot be had. */
        void letters() {
            Typeface t = names.get(font);
            waits = t == null && !names.failed(font) && !late();
            name.setTypeface(t != null ? t : plain);
            name.setTextColor(t != null ? Ui.ON_SURFACE : Ui.ON_SURFACE_VAR);
            name.setCompoundDrawables(null, null, waits ? spinner : null, null);
        }

        boolean turn(int level) {
            if (waits) spinner.setLevel(level);
            return waits;
        }
    }

    private final class Rows extends BaseAdapter {
        List<Font> fonts = new ArrayList<>();

        @Override
        public int getCount() {
            return fonts.size();
        }

        @Override
        public Object getItem(int i) {
            return fonts.get(i);
        }

        @Override
        public long getItemId(int i) {
            return i;
        }

        @Override
        public View getView(int i, View v, ViewGroup p) {
            Row r = v == null ? new Row() : (Row) v;
            r.show(fonts.get(i));
            return r;
        }
    }

    // ---- the font picked ----

    private void pick(Font f) {
        if (busy == R.string.downloading || busy == R.string.setting) return; // one thing at a time
        picked = f;
        look();
        rows.notifyDataSetChanged();
    }

    /** Shows it in its own letters: what is on the unit at once, any other from a sample. */
    private void look() {
        Font f = picked;
        shown = null;
        error = null;
        busy = R.string.loading_font;
        show();
        sayIfSlow();
        Mine.Item have = state == null ? null : state.find(f);
        (have != null ? Work.IO : Work.NET).execute(() -> run(f, () -> letters(have != null ? have : mine.sample(f))));
    }

    /** With its letters read, so that the main thread does not have to. */
    private Look letters(Mine.Item i) {
        Typeface r = Typeface.createFromFile(i.regular);
        return new Look(i, r, i.bold == null ? Typeface.create(r, Typeface.BOLD) : Typeface.createFromFile(i.bold));
    }

    private static final class Look {
        final Mine.Item item;
        final Typeface regular, bold;

        Look(Mine.Item i, Typeface r, Typeface b) {
            item = i;
            regular = r;
            bold = b;
        }
    }

    private interface Get {
        Look get() throws IOException, Ttf.Bad;
    }

    /** Off the main thread: gets f's letters, and shows them or what went wrong if f is still the one picked. */
    private void run(Font f, Get g) {
        Look got = null;
        String why = null;
        try {
            got = g.get();
        } catch (IOException e) {
            why = f.file == null ? Net.why(this, e) : getString(R.string.err_save);
        } catch (Ttf.Bad e) {
            why = getString(R.string.err_font, getString(e.why));
        } catch (RuntimeException e) {
            why = getString(R.string.err_font, getString(R.string.err_draw));
        } catch (OutOfMemoryError e) {
            why = getString(R.string.err_font, getString(R.string.err_large));
        }
        Look l = got;
        String err = why;
        Work.main(() -> {
            if (!f.equals(picked)) return;
            busy = 0;
            error = err;
            if (l != null) {
                shown = l.item;
                name.setTypeface(l.regular);
                sample[0].setTypeface(l.regular);
                sample[1].setTypeface(l.bold);
                sample[2].setTypeface(l.regular);
                sample[3].setTypeface(l.regular);
            }
            show();
        });
    }

    private Mine.Item here() {
        return state == null || picked == null ? null : state.find(picked);
    }

    /** An empty one takes no room. */
    private static void say(TextView v, String s) {
        v.setText(s);
        v.setVisibility(s.isEmpty() ? View.GONE : View.VISIBLE);
    }

    /** The right side, for what is picked and what is known of it. */
    private void show() {
        rail.dot(state != null && !state.next.equals(state.now));
        samples.setVisibility(picked != null && shown != null ? View.VISIBLE : View.INVISIBLE);
        if (picked == null) {
            name.setText("");
            about.setText(R.string.pick_one);
            say(note, "");
            say(status, error == null ? "" : error);
            status.setTextColor(Ui.ERROR);
            act.setVisibility(View.GONE);
            delete.setVisibility(View.GONE);
            return;
        }
        Mine.Item here = here();
        boolean next = here != null && here.md5.equals(state.next), now = here != null && here.md5.equals(state.now);
        boolean full = here == null && state != null && state.items.size() > Mine.MAX;
        if (shown == null) name.setTypeface(about.getTypeface());
        name.setText(picked.family);
        int k = java.util.Arrays.asList(KINDS).indexOf(picked.category);
        about.setText(picked == factory ? getString(R.string.factory_meta) : !picked.isGoogles() ? getString(R.string.usb_meta)
                : getString(R.string.meta, k > 0 ? getString(KIND_NAMES[k]) : picked.category, picked.license));

        boolean bad = shown == null && error != null && picked.file != null; // a file that is no good stays that way
        List<String> notes = new ArrayList<>();
        Mine.Item fit = shown != null && here != null ? here : shown;
        if (fit != null && fit.wider > 2) notes.add(getString(R.string.note_wide, fit.wider));
        if (fit != null && fit.cut) notes.add(getString(R.string.note_cut));
        if (picked.bold == picked.regular && !bad) notes.add(getString(R.string.note_nobold));
        boolean again = here != null && here.again;
        if (again) notes.add(getString(R.string.note_again));
        if (full && !bad) notes.add(getString(R.string.note_full, Mine.MAX));
        say(note, TextUtils.join("\n", notes));

        say(status, error != null ? error : next ? getString(now ? R.string.in_use : R.string.waiting) : "");
        status.setTextColor(error != null ? Ui.ERROR : now && next ? Ui.OK : Ui.SECONDARY);

        int label = busy != 0 ? busy : bad ? 0 : shown == null ? R.string.retry : here == null && picked.isGoogles() ? R.string.download
                : !next || again ? R.string.set : now ? 0 : R.string.restart;
        act.setTag(label);
        act.setVisibility(label == 0 || state == null ? View.GONE : View.VISIBLE);
        if (label != 0) act.setText(label == R.string.set && Ui.narrow(this) ? R.string.set_short : label);
        boolean on = busy == 0 && !(full && label != R.string.retry);
        act.setEnabled(on);
        act.setTextColor(on ? Ui.ON_PRIMARY : Ui.ON_SURFACE_VAR);
        delete.setVisibility(here != null && picked != factory && busy == 0 ? View.VISIBLE : View.GONE);
    }

    private void act() {
        Font f = picked;
        switch ((Integer) act.getTag()) {
        case R.string.retry:
            look();
            break;
        case R.string.download:
            begin(R.string.downloading);
            sayIfSlow();
            Work.NET.execute(() -> run(f, () -> {
                Mine.Item got = mine.add(f);
                read();
                return letters(got);
            }));
            break;
        case R.string.set:
            begin(R.string.setting);
            Mine.Item i = here();
            Work.IO.execute(() -> {
                try {
                    String n = mine.use(i != null ? i : mine.add(f));
                    Work.main(() -> watch(n));
                } catch (Ttf.Bad e) {
                    over(getString(R.string.err_font, getString(e.why)));
                } catch (IOException e) {
                    over(getString(R.string.err_save));
                } catch (Root.Refused e) {
                    over(getString(R.string.err_set, e.getMessage()));
                }
            });
            break;
        case R.string.restart:
            root.addView(new Ask(this, getString(R.string.ask_restart), getString(R.string.ask_restart_text), R.string.restart, () -> Work.IO.execute(() -> {
                try {
                    Root.restart();
                } catch (IOException | Root.Refused e) {
                    over(getString(R.string.err_root));
                }
            })));
            break;
        default:
        }
    }

    private void begin(int what) {
        busy = what;
        error = null;
        show();
    }

    private void delete() {
        Font f = picked;
        Mine.Item i = here();
        if (i == null || state == null) return;
        boolean now = i.md5.equals(state.now), next = i.md5.equals(state.next);
        String text = !next ? "" : getString(now ? R.string.ask_delete_now : R.string.ask_delete_next);
        root.addView(new Ask(this, getString(R.string.ask_delete, f.family), text, R.string.delete, () -> {
            begin(next ? R.string.setting : R.string.loading_font);
            Work.IO.execute(() -> {
                try {
                    String n = mine.delete(i, next);
                    if (next) Work.main(() -> watch(n));
                    else over(null);
                } catch (IOException e) {
                    over(getString(R.string.err_save));
                } catch (Root.Refused e) {
                    over(getString(R.string.err_set, e.getMessage()));
                }
            });
        }));
    }

    /** NEMESIS builds the files in a job of its queue: this is told when it is over. */
    private void watch(String number) {
        if (job != null) job.stopWatching();
        busy = R.string.setting;
        show();
        job = new Job(number, why -> Work.IO.execute(() -> {
            try {
                if (why != null || !chosen()) mine.undo();
            } catch (IOException | Root.Refused e) {
                // what is in use is read again below, and says so
            }
            over(why == null ? null : getString(R.string.err_set, why));
        }));
        job.watch();
    }

    /** The choice is what the head unit gets: a job taken out of the queue by hand ends without that. */
    private boolean chosen() throws IOException, Root.Refused {
        return mine.chosen().equals(Root.act("open"));
    }

    /** Off the main thread: what was being done is over. why: what to say, or null. */
    private void over(String why) {
        read();
        Work.main(() -> {
            job = null;
            busy = 0;
            if (why != null) error = why;
            follow();
            if (picked != null && shown == null && error == null && busy == 0) look();
            else show();
        });
    }

    /** Off the main thread: reads again what is on the unit and in use. */
    private void read() {
        Mine.State got = null;
        try {
            got = mine.read();
            names.open();
        } catch (IOException | Root.Refused e) {
            // NEMESIS did not answer: said below
        }
        Mine.State s = got;
        Work.main(() -> {
            if (s != null) state = s;
            else error = getString(R.string.err_root);
            fill();
            follow();
            if (s != null && !s.job.isEmpty() && job == null && busy != R.string.setting) watch(s.job);
            else show();
        });
    }
}
