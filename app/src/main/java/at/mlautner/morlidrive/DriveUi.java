package at.mlautner.morlidrive;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

final class DriveUi {
    static final int BACKGROUND = 0xff09121e;
    static final int SURFACE = 0xff142437;
    static final int BORDER = 0xff2b4155;
    static final int TEXT = 0xffeff5fc;
    static final int MUTED = 0xffb3c2d1;
    static final int BLUE = 0xff62dcff;
    static final int GREEN = 0xff87dfb6;
    static final int VIOLET = 0xffc7b5ff;
    static final int AMBER = 0xffffcc83;
    static final int RED = 0xffffa7a5;

    private final Context context;

    DriveUi(Context context) {
        this.context = context;
    }

    int dp(int size) {
        return Math.round(context.getResources().getDisplayMetrics().density * size);
    }

    LinearLayout column() {
        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    LinearLayout row() {
        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.HORIZONTAL);
        layout.setGravity(Gravity.CENTER_VERTICAL);
        return layout;
    }

    TextView text(String content, int size, int color) {
        TextView view = new TextView(context);
        view.setText(content);
        view.setTextSize(size);
        view.setTextColor(color==BLUE?Palette.color(context,"menu",color):color);
        return view;
    }

    // TextView.setText can trigger a full measure pass, even for equal strings.
    static void updateText(TextView label,String text){
        if(!android.text.TextUtils.equals(label.getText(),text))label.setText(text);
    }

    TextView title(String content, int size, int color) {
        TextView view = text(content, size, color);
        view.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return view;
    }

    GradientDrawable panel(int color, int radius, int stroke) {
        GradientDrawable background = new GradientDrawable();
        background.setColor(color==SURFACE?Palette.color(context,"surface",color):color);
        background.setCornerRadius(dp(radius));
        if (stroke != Color.TRANSPARENT) background.setStroke(dp(1), stroke);
        return background;
    }

    Button button(String text, int accent, boolean selected, Runnable action) {
        if(accent==BLUE)accent=Palette.color(context,"menu",accent);
        Button button = new Button(context);
        int tint = selected ? 0xff263648 : Palette.color(context,"surface",SURFACE);
        int fill = tint & 0xff000000
                | ((Color.red(tint) * 4 + Color.red(accent)) / 5 << 16)
                | ((Color.green(tint) * 4 + Color.green(accent)) / 5 << 8)
                | (Color.blue(tint) * 4 + Color.blue(accent)) / 5;
        button.setBackground(new RippleDrawable(ColorStateList.valueOf(0x35ffffff),
                panel(selected ? accent : fill, 14, selected ? accent : BORDER), null));
        button.setText(text);
        button.setTextColor(selected ? 0xff0b1c2a : accent);
        button.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        button.setTextSize(15);
        button.setAllCaps(false);
        button.setMaxLines(1);
        button.setGravity(Gravity.CENTER);
        button.setHorizontallyScrolling(false);
        button.setEllipsize(TextUtils.TruncateAt.END);
        button.setMinHeight(dp(48));
        button.setMinimumHeight(dp(48));
        button.setMinWidth(0);
        button.setMinimumWidth(0);
        button.setPadding(dp(8), dp(4), dp(8), dp(4));
        button.setSelected(selected);
        button.setOnClickListener(v -> action.run());
        return button;
    }

    Button tile(String label, int icon, int accent, boolean active, Runnable action) {
        Button b = button(label, accent, active, action);
        b.setStateListAnimator(null);
        b.setTextSize(12);
        b.setIncludeFontPadding(false);
        b.setPadding(dp(3), dp(3), dp(3), dp(3));
        android.graphics.drawable.Drawable glyph = context.getDrawable(icon).mutate();
        glyph.setTint(active ? BACKGROUND : accent==BLUE?Palette.color(context,"menu",accent):accent);
        glyph.setBounds(0,0,dp(22),dp(22));
        b.setCompoundDrawables(null,glyph,null,null);
        b.setCompoundDrawablePadding(dp(3));
        return b;
    }

    void compactTile(Button button){
        android.graphics.drawable.Drawable icon=button.getCompoundDrawables()[1];
        icon.setBounds(0,0,dp(17),dp(17));
        button.setCompoundDrawables(null,icon,null,null);
        button.setCompoundDrawablePadding(dp(2));
        button.setTextSize(11);
        button.setPadding(dp(3),dp(4),dp(3),dp(3));
        button.setMinWidth(dp(54));
    }

    Button tab(String label, int icon, boolean active, Runnable action) {
        Button b = tile(label,icon,active ? BLUE : MUTED,false,action);
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33ffffff),
                panel(active ? 0xff15374b : BACKGROUND,14,Color.TRANSPARENT),null));
        b.setSelected(active);
        return b;
    }

    void add(LinearLayout parent, View child) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(7);
        parent.addView(child, lp);
    }

    void action(LinearLayout parent, String label, int accent, Runnable task) {
        add(parent, button(label, accent, false, task));
    }

    LinearLayout card(LinearLayout parent, String label, int color) {
        LinearLayout card = column();
        card.setBackground(panel(SURFACE, 16, BORDER));
        card.setPadding(dp(16), dp(9), dp(16), dp(15));
        add(card, title(label, 18, color));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(12);
        parent.addView(card, lp);
        return card;
    }

    EditText field(LinearLayout layout, String label, String hint, String value, int type) {
        TextView caption = text(label, 14, MUTED);
        add(layout, caption);
        EditText edit = new EditText(context);
        edit.setId(View.generateViewId());
        caption.setLabelFor(edit.getId());
        edit.setSingleLine(true);
        edit.setInputType(type);
        edit.setText(value);
        edit.setHint(hint);
        edit.setTextColor(TEXT);
        edit.setHintTextColor(MUTED);
        edit.setBackground(panel(BACKGROUND, 9, BORDER));
        edit.setPadding(dp(12), dp(7), dp(12), dp(7));
        edit.setMinHeight(dp(48));
        add(layout, edit);
        return edit;
    }

    ScrollView scroll(View content) {
        ScrollView scroll = new ScrollView(context);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        scroll.setPadding(dp(16), dp(13), dp(16), dp(16));
        scroll.addView(content);
        return scroll;
    }
}
