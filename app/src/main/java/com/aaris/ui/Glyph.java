package com.aaris.ui;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Locale;

/**
 * Outline icons in the style of the design (thin rounded strokes with a soft glow), drawn
 * from simple geometry in a 24x24 box so no image assets are needed.
 */
public final class Glyph extends Drawable {
    public enum Kind {
        BACK, BELL, GEAR, CAMERA, IMAGE, LEAF, SPROUT, CHART, CLIPBOARD, BUG, MEDKIT, SHIELD, LAYERS,
        CALENDAR, RULER, CUBE, HOME, THERMO, BULB, FLASK, HEART, DROP, SLIDERS, CLOCK, PIN, PLAY,
        DATABASE, BOOK, SEARCH, DOWNLOAD, CAP, AWARD, WRENCH, SAVE, SCAN, PLUS, CHAT, GRID, USER,
        FISH, TREE, TRACTOR, DRONE, ARROW
    }

    private final Kind kind;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final int sizePx;

    public Glyph(Kind kind, int color, int sizePx, boolean glow) {
        this.kind = kind;
        this.sizePx = sizePx;
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setColor(color);
        if (glow) {
            paint.setShadowLayer(sizePx / 7f, 0, 0, 0xCC3DDC5A);
        }
        paint.setStrokeWidth(1.7f);
        build(path);
    }

    /** Picks an icon from an action or tab label ("Health Check" -> heart, "Soil Map" -> pin, ...). */
    public static Kind forLabel(String label) {
        String l = label.toLowerCase(Locale.ROOT);
        Object[][] rules = {
                {Kind.CHAT, "assistant", "ask", "smart search"},
                {Kind.SEARCH, "search"},
                {Kind.IMAGE, "gallery", "images"},
                {Kind.CAMERA, "camera", "capture"},
                {Kind.SCAN, "identify", "detect", "scan", "diagnos"},
                {Kind.CUBE, "3d", "(ar)", "ar view", "ar practice", "ar on", "model", "visualiz"},
                {Kind.DATABASE, "database", "sqlite", "my data", "archive"},
                {Kind.DOWNLOAD, "update", "download", "package", "import"},
                {Kind.CAP, "educat", "training", "learning", "train"},
                {Kind.AWARD, "certif", "grade", "quality", "standard"},
                {Kind.MEDKIT, "vaccin", "treat", "medic"},
                {Kind.HEART, "health", "status"},
                {Kind.SHIELD, "prevent", "ipm", "protect", "sanitation", "rrevent"},
                {Kind.WRENCH, "mainten", "service", "repair", "pump", "pipe", "machine", "equipment"},
                {Kind.SAVE, "save"},
                {Kind.PLUS, "add "},
                {Kind.CLOCK, "watering schedule", "timing", "clock", "flight time"},
                {Kind.CALENDAR, "plan", "schedule", "calendar", "rotation", "harvest"},
                {Kind.RULER, "measur", "ruler", "size", "edit"},
                {Kind.THERMO, "environment", "temp", "climate"},
                {Kind.BULB, "light"},
                {Kind.DROP, "water", "irrigat", "drip", "hydropon", "spray"},
                {Kind.FLASK, "nutrient", "chemical", "herbicide", "fertil", "analy", "soil", "amendment"},
                {Kind.SLIDERS, "control", "automation", "setting", "optimiz", "integration"},
                {Kind.PIN, "map", "gis", "field", "mission", "location", "market"},
                {Kind.PLAY, "simulat", "video", "operate", "watch"},
                {Kind.BOOK, "library", "knowledge", "guide", "info", "course", "manual", "learn", "article",
                        "reference", "requirement", "life cycle", "profile", "database"},
                {Kind.CHART, "monitor", "yield", "growth", "chart", "count", "estimat", "predict", "cost",
                        "profit", "population", "report", "analytic", "utiliz", "nutrients", "forecast"},
                {Kind.CLIPBOARD, "record", "history", "test", "task"},
                {Kind.BUG, "pest", "insect", "pollinator", "beneficial", "vector"},
                {Kind.FISH, "fish", "aqua"},
                {Kind.TREE, "forest", "tree", "agroforest", "carbon"},
                {Kind.TRACTOR, "fleet", "tractor"},
                {Kind.DRONE, "drone", "flight"},
                {Kind.LEAF, "disease", "leaf", "cultivation", "details"},
                {Kind.HOME, "home", "dashboard", "flock", "house", "farm", "greenhouse"},
                {Kind.USER, "herd", "community", "user"},
                {Kind.LAYERS, "layer", "layout", "design", "vertical", "template", "structure", "material"},
                {Kind.SPROUT, "crop", "plant", "weed", "variety", "breed", "feed", "fruit"},
        };
        for (Object[] rule : rules) {
            for (int i = 1; i < rule.length; i++) {
                if (l.contains((String) rule[i])) {
                    return (Kind) rule[0];
                }
            }
        }
        return Kind.GRID;
    }

    @Override
    public int getIntrinsicWidth() {
        return sizePx;
    }

    @Override
    public int getIntrinsicHeight() {
        return sizePx;
    }

    @Override
    public void draw(@NonNull Canvas canvas) {
        Rect b = getBounds();
        float s = Math.min(b.width(), b.height()) / 24f;
        canvas.save();
        canvas.translate(b.left + (b.width() - 24 * s) / 2f, b.top + (b.height() - 24 * s) / 2f);
        canvas.scale(s, s);
        canvas.drawPath(path, paint);
        canvas.restore();
    }

    private static void line(Path p, float x1, float y1, float x2, float y2) {
        p.moveTo(x1, y1);
        p.lineTo(x2, y2);
    }

    private static void poly(Path p, boolean close, float... xy) {
        p.moveTo(xy[0], xy[1]);
        for (int i = 2; i < xy.length; i += 2) {
            p.lineTo(xy[i], xy[i + 1]);
        }
        if (close) {
            p.close();
        }
    }

    private static void circle(Path p, float cx, float cy, float r) {
        p.addCircle(cx, cy, r, Path.Direction.CW);
    }

    private static void rrect(Path p, float l, float t, float r, float b, float rad) {
        p.addRoundRect(new RectF(l, t, r, b), rad, rad, Path.Direction.CW);
    }

    private static void arc(Path p, float l, float t, float r, float b, float start, float sweep) {
        p.addArc(new RectF(l, t, r, b), start, sweep);
    }

    private void build(Path p) {
        switch (kind) {
            case BACK:
                line(p, 20, 12, 4, 12);
                poly(p, false, 10, 6, 4, 12, 10, 18);
                break;
            case ARROW:
                line(p, 4, 12, 19, 12);
                poly(p, false, 14, 7, 19, 12, 14, 17);
                break;
            case BELL:
                p.moveTo(6, 17);
                p.lineTo(6, 11);
                p.arcTo(new RectF(6, 5, 18, 17), 180, 180, false);
                p.lineTo(18, 17);
                p.lineTo(20, 19);
                p.lineTo(4, 19);
                p.close();
                line(p, 10, 21.5f, 14, 21.5f);
                line(p, 12, 3, 12, 5);
                break;
            case GEAR:
                circle(p, 12, 12, 3);
                circle(p, 12, 12, 6.8f);
                for (int i = 0; i < 8; i++) {
                    double a = Math.PI / 4 * i;
                    line(p, 12 + (float) Math.cos(a) * 6.8f, 12 + (float) Math.sin(a) * 6.8f,
                            12 + (float) Math.cos(a) * 9.5f, 12 + (float) Math.sin(a) * 9.5f);
                }
                break;
            case CAMERA:
                rrect(p, 3, 7, 21, 19.5f, 2.5f);
                poly(p, false, 8, 7, 9.5f, 4.5f, 14.5f, 4.5f, 16, 7);
                circle(p, 12, 13.2f, 3.5f);
                break;
            case IMAGE:
                rrect(p, 3, 4, 21, 20, 2.5f);
                poly(p, false, 3, 17, 9, 11, 14, 16, 17, 13, 21, 17);
                circle(p, 16, 8.5f, 1.5f);
                break;
            case LEAF:
                p.moveTo(5, 19);
                p.cubicTo(5, 9, 11, 5, 20, 4);
                p.cubicTo(19, 13, 15, 19, 5, 19);
                p.close();
                line(p, 5, 19, 14, 10);
                line(p, 10, 14, 10, 10);
                line(p, 10, 14, 14, 14);
                break;
            case SPROUT:
                line(p, 12, 21, 12, 11);
                p.moveTo(12, 14);
                p.cubicTo(8, 14, 5, 11, 5, 7);
                p.cubicTo(9, 7, 12, 10, 12, 14);
                p.moveTo(12, 11);
                p.cubicTo(12, 7, 15, 4, 19, 4);
                p.cubicTo(19, 8, 16, 11, 12, 11);
                line(p, 7, 21, 17, 21);
                break;
            case CHART:
                rrect(p, 4, 14, 8, 20, 1.5f);
                rrect(p, 10, 9, 14, 20, 1.5f);
                rrect(p, 16, 4, 20, 20, 1.5f);
                break;
            case CLIPBOARD:
                rrect(p, 5, 5, 19, 21, 2);
                rrect(p, 9, 3, 15, 7, 1);
                line(p, 8.5f, 11.5f, 15.5f, 11.5f);
                line(p, 8.5f, 15, 15.5f, 15);
                line(p, 8.5f, 18.5f, 12.5f, 18.5f);
                break;
            case BUG:
                p.addOval(new RectF(8, 8.5f, 16, 20.5f), Path.Direction.CW);
                circle(p, 12, 6.3f, 2.3f);
                line(p, 12, 10, 12, 20.5f);
                line(p, 8, 12, 4, 10);
                line(p, 8, 15, 4, 15);
                line(p, 8.5f, 18, 4.5f, 20.5f);
                line(p, 16, 12, 20, 10);
                line(p, 16, 15, 20, 15);
                line(p, 15.5f, 18, 19.5f, 20.5f);
                line(p, 10.5f, 4.5f, 9, 2.5f);
                line(p, 13.5f, 4.5f, 15, 2.5f);
                break;
            case MEDKIT:
                rrect(p, 4, 7, 20, 20.5f, 2);
                poly(p, false, 9, 7, 9, 4.5f, 15, 4.5f, 15, 7);
                line(p, 12, 10.5f, 12, 17);
                line(p, 8.8f, 13.8f, 15.2f, 13.8f);
                break;
            case SHIELD:
                p.moveTo(12, 3);
                p.lineTo(20, 6);
                p.lineTo(20, 11);
                p.cubicTo(20, 16, 16.5f, 19.5f, 12, 21);
                p.cubicTo(7.5f, 19.5f, 4, 16, 4, 11);
                p.lineTo(4, 6);
                p.close();
                poly(p, false, 8.5f, 12, 11, 14.5f, 15.5f, 9.5f);
                break;
            case LAYERS:
                poly(p, true, 12, 3, 21, 8, 12, 13, 3, 8);
                poly(p, false, 3, 12, 12, 17, 21, 12);
                poly(p, false, 3, 16, 12, 21, 21, 16);
                break;
            case CALENDAR:
                rrect(p, 3, 5, 21, 21, 2.5f);
                line(p, 3, 10, 21, 10);
                line(p, 8, 3, 8, 7);
                line(p, 16, 3, 16, 7);
                line(p, 7.5f, 14, 8, 14);
                line(p, 11.8f, 14, 12.2f, 14);
                line(p, 16, 14, 16.5f, 14);
                line(p, 7.5f, 17.5f, 8, 17.5f);
                line(p, 11.8f, 17.5f, 12.2f, 17.5f);
                break;
            case RULER:
                poly(p, true, 3, 16, 16, 3, 21, 8, 8, 21);
                line(p, 7, 12, 9, 14);
                line(p, 10, 9, 12.5f, 11.5f);
                line(p, 13, 6, 15, 8);
                break;
            case CUBE:
                poly(p, true, 12, 2.5f, 20.5f, 7, 20.5f, 17, 12, 21.5f, 3.5f, 17, 3.5f, 7);
                poly(p, false, 3.5f, 7, 12, 11.5f, 20.5f, 7);
                line(p, 12, 11.5f, 12, 21.5f);
                break;
            case HOME:
                poly(p, false, 3, 11, 12, 3, 21, 11);
                poly(p, false, 5.5f, 9, 5.5f, 21, 18.5f, 21, 18.5f, 9);
                poly(p, false, 10, 21, 10, 15, 14, 15, 14, 21);
                break;
            case THERMO:
                p.moveTo(10, 14.5f);
                p.lineTo(10, 5);
                p.arcTo(new RectF(10, 3, 14, 7), 180, 180, false);
                p.lineTo(14, 14.5f);
                circle(p, 12, 17.5f, 3.5f);
                line(p, 17, 6, 19, 6);
                line(p, 17, 9, 19, 9);
                line(p, 17, 12, 19, 12);
                break;
            case BULB:
                arc(p, 6, 3, 18, 15, 140, 260);
                poly(p, false, 9.5f, 14, 9.5f, 17.5f, 14.5f, 17.5f, 14.5f, 14);
                line(p, 10, 20.5f, 14, 20.5f);
                break;
            case FLASK:
                line(p, 8.5f, 3, 15.5f, 3);
                p.moveTo(10, 3);
                p.lineTo(10, 9);
                p.lineTo(4.5f, 18.5f);
                p.quadTo(3.8f, 21, 6.5f, 21);
                p.lineTo(17.5f, 21);
                p.quadTo(20.2f, 21, 19.5f, 18.5f);
                p.lineTo(14, 9);
                p.lineTo(14, 3);
                line(p, 7, 15, 17, 15);
                break;
            case HEART:
                p.moveTo(12, 20);
                p.cubicTo(4, 14.5f, 2, 10.5f, 4, 7);
                p.cubicTo(6, 4, 10, 4.2f, 12, 7.5f);
                p.cubicTo(14, 4.2f, 18, 4, 20, 7);
                p.cubicTo(22, 10.5f, 20, 14.5f, 12, 20);
                p.close();
                break;
            case DROP:
                p.moveTo(12, 3);
                p.cubicTo(12, 3, 5, 11, 5, 15);
                p.cubicTo(5, 19, 8, 21.5f, 12, 21.5f);
                p.cubicTo(16, 21.5f, 19, 19, 19, 15);
                p.cubicTo(19, 11, 12, 3, 12, 3);
                p.close();
                break;
            case SLIDERS:
                line(p, 6, 3, 6, 12.8f);
                line(p, 6, 17.2f, 6, 21);
                circle(p, 6, 15, 2.2f);
                line(p, 12, 3, 12, 5.8f);
                line(p, 12, 10.2f, 12, 21);
                circle(p, 12, 8, 2.2f);
                line(p, 18, 3, 18, 10.8f);
                line(p, 18, 15.2f, 18, 21);
                circle(p, 18, 13, 2.2f);
                break;
            case CLOCK:
                circle(p, 12, 12, 9);
                poly(p, false, 12, 7, 12, 12, 15.5f, 14.5f);
                break;
            case PIN:
                p.moveTo(12, 21.5f);
                p.cubicTo(7.5f, 16.5f, 5, 13, 5, 9.5f);
                p.arcTo(new RectF(5, 2.5f, 19, 16.5f), 180, 180, false);
                p.cubicTo(19, 13, 16.5f, 16.5f, 12, 21.5f);
                p.close();
                circle(p, 12, 9.5f, 2.5f);
                break;
            case PLAY:
                circle(p, 12, 12, 9);
                poly(p, true, 10, 8, 16, 12, 10, 16);
                break;
            case DATABASE:
                p.addOval(new RectF(5, 3, 19, 8), Path.Direction.CW);
                line(p, 5, 5.5f, 5, 18.5f);
                line(p, 19, 5.5f, 19, 18.5f);
                arc(p, 5, 9.5f, 19, 14.5f, 0, 180);
                arc(p, 5, 16, 19, 21, 0, 180);
                break;
            case BOOK:
                p.moveTo(12, 6);
                p.cubicTo(9, 4.5f, 6, 4.5f, 3, 5);
                p.lineTo(3, 19);
                p.cubicTo(6, 18.5f, 9, 18.5f, 12, 20);
                p.cubicTo(15, 18.5f, 18, 18.5f, 21, 19);
                p.lineTo(21, 5);
                p.cubicTo(18, 4.5f, 15, 4.5f, 12, 6);
                p.close();
                line(p, 12, 6, 12, 20);
                break;
            case SEARCH:
                circle(p, 10.5f, 10.5f, 6.5f);
                line(p, 15.5f, 15.5f, 21, 21);
                break;
            case DOWNLOAD:
                line(p, 12, 3, 12, 15);
                poly(p, false, 7, 10, 12, 15, 17, 10);
                poly(p, false, 4, 17, 4, 21, 20, 21, 20, 17);
                break;
            case CAP:
                poly(p, true, 12, 4, 22, 9, 12, 14, 2, 9);
                p.moveTo(6, 11);
                p.lineTo(6, 16);
                p.cubicTo(9, 18.5f, 15, 18.5f, 18, 16);
                p.lineTo(18, 11);
                line(p, 22, 9, 22, 14);
                break;
            case AWARD:
                circle(p, 12, 9, 6);
                circle(p, 12, 9, 2.5f);
                poly(p, false, 8.5f, 13.8f, 7, 21, 12, 18.5f, 17, 21, 15.5f, 13.8f);
                break;
            case WRENCH:
                line(p, 4, 20, 12.5f, 11.5f);
                arc(p, 11, 3, 21, 13, 160, 290);
                break;
            case SAVE:
                rrect(p, 4, 4, 20, 20, 2);
                poly(p, false, 8, 4, 8, 9, 15, 9, 15, 4);
                rrect(p, 7.5f, 13, 16.5f, 20, 1);
                break;
            case SCAN:
                poly(p, false, 3, 8, 3, 3, 8, 3);
                poly(p, false, 16, 3, 21, 3, 21, 8);
                poly(p, false, 3, 16, 3, 21, 8, 21);
                poly(p, false, 16, 21, 21, 21, 21, 16);
                line(p, 12, 8, 12, 16);
                line(p, 8, 12, 16, 12);
                break;
            case PLUS:
                rrect(p, 3.5f, 3.5f, 20.5f, 20.5f, 3);
                line(p, 12, 8, 12, 16);
                line(p, 8, 12, 16, 12);
                break;
            case CHAT:
                rrect(p, 3, 4, 21, 17, 3);
                poly(p, false, 8, 17, 7, 21, 12, 17);
                line(p, 7.5f, 9, 16.5f, 9);
                line(p, 7.5f, 12.5f, 13.5f, 12.5f);
                break;
            case USER:
                circle(p, 12, 8, 4);
                arc(p, 4, 13.5f, 20, 29.5f, 180, 180);
                break;
            case FISH:
                p.addOval(new RectF(3, 7, 17, 17), Path.Direction.CW);
                poly(p, true, 16.5f, 12, 21, 8, 21, 16);
                circle(p, 7, 11, 0.6f);
                break;
            case TREE:
                poly(p, true, 12, 2.5f, 18, 10, 15, 10, 20, 16.5f, 4, 16.5f, 9, 10, 6, 10);
                line(p, 12, 16.5f, 12, 21.5f);
                break;
            case TRACTOR:
                circle(p, 7, 16, 4);
                circle(p, 18, 17.5f, 2.5f);
                poly(p, false, 4, 12.5f, 4, 6, 11, 6, 12.5f, 12);
                poly(p, false, 11, 16, 15.5f, 16);
                poly(p, false, 12.5f, 12, 20.5f, 12, 20.5f, 16);
                line(p, 16, 12, 16, 7);
                break;
            case DRONE:
                rrect(p, 9, 9, 15, 15, 1.5f);
                line(p, 9, 9, 6.5f, 6.5f);
                line(p, 15, 9, 17.5f, 6.5f);
                line(p, 9, 15, 6.5f, 17.5f);
                line(p, 15, 15, 17.5f, 17.5f);
                circle(p, 5, 5, 2.5f);
                circle(p, 19, 5, 2.5f);
                circle(p, 5, 19, 2.5f);
                circle(p, 19, 19, 2.5f);
                break;
            case GRID:
            default:
                rrect(p, 3.5f, 3.5f, 10.5f, 10.5f, 2);
                rrect(p, 13.5f, 3.5f, 20.5f, 10.5f, 2);
                rrect(p, 3.5f, 13.5f, 10.5f, 20.5f, 2);
                rrect(p, 13.5f, 13.5f, 20.5f, 20.5f, 2);
                break;
        }
    }

    @Override
    public void setAlpha(int alpha) {
        paint.setAlpha(alpha);
    }

    @Override
    public void setColorFilter(@Nullable ColorFilter colorFilter) {
        paint.setColorFilter(colorFilter);
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
