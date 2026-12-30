package com.daylight.solos.contextual.shade;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/**
 * Pure monochrome vector icon renderer for Sol:OS Contextual Quick Settings.
 * Draws crisp 24-unit normalized geometric icons directly onto hardware-accelerated Canvas
 * (zero bitmaps, zero external icon fonts, zero color leaks).
 */
public final class SolIconView extends View {

    private String iconKey = "sparkles";
    private int tintColor = SolTheme.OS_900;
    private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF rect = new RectF();

    public SolIconView(Context context) {
        super(context);
        strokePaint.setStyle(Paint.Style.STROKE);
        strokePaint.setStrokeCap(Paint.Cap.ROUND);
        strokePaint.setStrokeJoin(Paint.Join.ROUND);
        fillPaint.setStyle(Paint.Style.FILL);
        setTint(tintColor);
    }

    public void setIcon(String key, int color) {
        this.iconKey = key == null ? "sparkles" : key;
        setTint(color);
        invalidate();
    }

    public void setTint(int color) {
        this.tintColor = color;
        strokePaint.setColor(color);
        fillPaint.setColor(color);
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        float size = Math.min(w, h);
        float scale = size / 24f;
        float tx = (w - size) * 0.5f;
        float ty = (h - size) * 0.5f;

        canvas.save();
        canvas.translate(tx, ty);
        canvas.scale(scale, scale);
        strokePaint.setStrokeWidth(1.9f);

        switch (iconKey) {
            case "light_ring":
                // Iconic concentric illumination ring
                canvas.drawCircle(12f, 12f, 9f, strokePaint);
                canvas.drawCircle(12f, 12f, 5.2f, strokePaint);
                canvas.drawCircle(12f, 12f, 1.3f, fillPaint);
                break;

            case "sun_ring":
                canvas.drawCircle(12f, 12f, 5f, strokePaint);
                for (int i = 0; i < 8; i++) {
                    double a = i * Math.PI / 4.0;
                    canvas.drawLine(
                            (float) (12 + Math.cos(a) * 7.6),
                            (float) (12 + Math.sin(a) * 7.6),
                            (float) (12 + Math.cos(a) * 10.2),
                            (float) (12 + Math.sin(a) * 10.2),
                            strokePaint);
                }
                break;

            case "video":
                rect.set(2.5f, 6.5f, 15.5f, 17.5f);
                canvas.drawRoundRect(rect, 2.2f, 2.2f, strokePaint);
                path.reset();
                path.moveTo(15.5f, 10.2f);
                path.lineTo(21.2f, 7.2f);
                path.lineTo(21.2f, 16.8f);
                path.lineTo(15.5f, 13.8f);
                canvas.drawPath(path, strokePaint);
                break;

            case "shield":
                path.reset();
                path.moveTo(12f, 2.5f);
                path.lineTo(19.5f, 5.8f);
                path.lineTo(19.5f, 11.8f);
                path.cubicTo(19.5f, 16.6f, 16.2f, 19.8f, 12f, 21.5f);
                path.cubicTo(7.8f, 19.8f, 4.5f, 16.6f, 4.5f, 11.8f);
                path.lineTo(4.5f, 5.8f);
                path.close();
                canvas.drawPath(path, strokePaint);
                break;

            case "headphones":
                rect.set(4f, 4.5f, 20f, 20.5f);
                canvas.drawArc(rect, 180f, 180f, false, strokePaint);
                rect.set(3.5f, 12.5f, 7.5f, 19.5f);
                canvas.drawRoundRect(rect, 2f, 2f, strokePaint);
                rect.set(16.5f, 12.5f, 20.5f, 19.5f);
                canvas.drawRoundRect(rect, 2f, 2f, strokePaint);
                break;

            case "note_pad":
            case "edit":
                rect.set(4.5f, 3.5f, 19.5f, 20.5f);
                canvas.drawRoundRect(rect, 2.2f, 2.2f, strokePaint);
                canvas.drawLine(8f, 8.5f, 16f, 8.5f, strokePaint);
                canvas.drawLine(8f, 12.5f, 16f, 12.5f, strokePaint);
                canvas.drawLine(8f, 16.5f, 13f, 16.5f, strokePaint);
                break;

            case "timer":
            case "clock":
                canvas.drawCircle(12f, 13f, 8f, strokePaint);
                canvas.drawLine(12f, 9f, 12f, 13f, strokePaint);
                canvas.drawLine(12f, 13f, 15.2f, 14.8f, strokePaint);
                if ("timer".equals(iconKey)) {
                    canvas.drawLine(9.5f, 2.8f, 14.5f, 2.8f, strokePaint);
                    canvas.drawLine(12f, 2.8f, 12f, 5f, strokePaint);
                }
                break;

            case "bookmark":
                path.reset();
                path.moveTo(6f, 3.5f);
                path.lineTo(18f, 3.5f);
                path.lineTo(18f, 20.5f);
                path.lineTo(12f, 16f);
                path.lineTo(6f, 20.5f);
                path.close();
                canvas.drawPath(path, strokePaint);
                break;

            case "check_circle":
                canvas.drawCircle(12f, 12f, 9f, strokePaint);
                path.reset();
                path.moveTo(8f, 12.3f);
                path.lineTo(10.8f, 15.1f);
                path.lineTo(16.4f, 9.2f);
                canvas.drawPath(path, strokePaint);
                break;

            case "calendar":
                rect.set(3.5f, 5f, 20.5f, 20.5f);
                canvas.drawRoundRect(rect, 2.2f, 2.2f, strokePaint);
                canvas.drawLine(3.5f, 9.8f, 20.5f, 9.8f, strokePaint);
                canvas.drawLine(8f, 3f, 8f, 6.5f, strokePaint);
                canvas.drawLine(16f, 3f, 16f, 6.5f, strokePaint);
                break;

            case "mail":
                rect.set(3f, 5.5f, 21f, 18.5f);
                canvas.drawRoundRect(rect, 2f, 2f, strokePaint);
                path.reset();
                path.moveTo(3.5f, 6.5f);
                path.lineTo(12f, 13f);
                path.lineTo(20.5f, 6.5f);
                canvas.drawPath(path, strokePaint);
                break;

            case "music":
                canvas.drawCircle(7.5f, 17.5f, 2.5f, strokePaint);
                canvas.drawCircle(17.5f, 15.5f, 2.5f, strokePaint);
                path.reset();
                path.moveTo(10f, 17.5f);
                path.lineTo(10f, 5.5f);
                path.lineTo(20f, 3.8f);
                path.lineTo(20f, 15.5f);
                canvas.drawPath(path, strokePaint);
                break;

            case "book":
            case "book_open":
                path.reset();
                path.moveTo(12f, 6f);
                path.cubicTo(9.5f, 4.5f, 6f, 4.5f, 3.5f, 5.5f);
                path.lineTo(3.5f, 19f);
                path.cubicTo(6f, 18f, 9.5f, 18f, 12f, 19.5f);
                path.cubicTo(14.5f, 18f, 18f, 18f, 20.5f, 19f);
                path.lineTo(20.5f, 5.5f);
                path.cubicTo(18f, 4.5f, 14.5f, 4.5f, 12f, 6f);
                path.moveTo(12f, 6f);
                path.lineTo(12f, 19.5f);
                canvas.drawPath(path, strokePaint);
                break;

            case "wifi":
                canvas.drawCircle(12f, 18.5f, 1.3f, fillPaint);
                rect.set(8f, 13.5f, 16f, 21.5f);
                canvas.drawArc(rect, 225f, 90f, false, strokePaint);
                rect.set(4.5f, 9.5f, 19.5f, 24.5f);
                canvas.drawArc(rect, 225f, 90f, false, strokePaint);
                rect.set(1.2f, 5.5f, 22.8f, 27.1f);
                canvas.drawArc(rect, 228f, 84f, false, strokePaint);
                break;

            case "bluetooth":
                path.reset();
                path.moveTo(7f, 7.5f);
                path.lineTo(16.5f, 16.5f);
                path.lineTo(11.5f, 20.5f);
                path.lineTo(11.5f, 3.5f);
                path.lineTo(16.5f, 7.5f);
                path.lineTo(7f, 16.5f);
                canvas.drawPath(path, strokePaint);
                break;

            case "moon_quiet":
                path.reset();
                path.moveTo(18.5f, 14.2f);
                path.cubicTo(17.1f, 14.7f, 15.6f, 14.8f, 14.0f, 14.4f);
                path.cubicTo(10.7f, 13.5f, 8.8f, 10.1f, 9.6f, 6.8f);
                path.cubicTo(9.9f, 5.7f, 10.4f, 4.7f, 11.2f, 3.9f);
                path.cubicTo(7.2f, 4.3f, 4.2f, 7.7f, 4.2f, 11.8f);
                path.cubicTo(4.2f, 16.2f, 7.8f, 19.8f, 12.2f, 19.8f);
                path.cubicTo(15.2f, 19.8f, 17.8f, 18.1f, 19.1f, 15.6f);
                path.close();
                canvas.drawPath(path, strokePaint);
                break;

            case "contrast":
                canvas.drawCircle(12f, 12f, 8.8f, strokePaint);
                rect.set(3.2f, 3.2f, 20.8f, 20.8f);
                canvas.drawArc(rect, -90f, 180f, true, fillPaint);
                break;

            case "rotate_lock":
                rect.set(4.5f, 4.5f, 19.5f, 19.5f);
                canvas.drawArc(rect, -40f, 290f, false, strokePaint);
                rect.set(9.5f, 11f, 14.5f, 15.2f);
                canvas.drawRoundRect(rect, 1f, 1f, strokePaint);
                rect.set(10.5f, 8.5f, 13.5f, 11.5f);
                canvas.drawArc(rect, 180f, 180f, false, strokePaint);
                break;

            case "airplane":
                path.reset();
                path.moveTo(12f, 3f);
                path.lineTo(14f, 9.5f);
                path.lineTo(20.5f, 12.5f);
                path.lineTo(20.5f, 14.5f);
                path.lineTo(14f, 13.2f);
                path.lineTo(14f, 18f);
                path.lineTo(16.5f, 19.8f);
                path.lineTo(16.5f, 21f);
                path.lineTo(12f, 19.8f);
                path.lineTo(7.5f, 21f);
                path.lineTo(7.5f, 19.8f);
                path.lineTo(10f, 18f);
                path.lineTo(10f, 13.2f);
                path.lineTo(3.5f, 14.5f);
                path.lineTo(3.5f, 12.5f);
                path.lineTo(10f, 9.5f);
                path.close();
                canvas.drawPath(path, strokePaint);
                break;

            case "plus_square":
                rect.set(4f, 4f, 20f, 20f);
                canvas.drawRoundRect(rect, 2.5f, 2.5f, strokePaint);
                canvas.drawLine(12f, 8f, 12f, 16f, strokePaint);
                canvas.drawLine(8f, 12f, 16f, 12f, strokePaint);
                break;

            case "mic":
                rect.set(9f, 3.5f, 15f, 13.5f);
                canvas.drawRoundRect(rect, 3f, 3f, strokePaint);
                rect.set(6f, 8.5f, 18f, 17f);
                canvas.drawArc(rect, 0f, 180f, false, strokePaint);
                canvas.drawLine(12f, 17f, 12f, 20.5f, strokePaint);
                canvas.drawLine(9f, 20.5f, 15f, 20.5f, strokePaint);
                break;

            case "layers":
                path.reset();
                path.moveTo(12f, 4f);
                path.lineTo(20.5f, 8.5f);
                path.lineTo(12f, 13f);
                path.lineTo(3.5f, 8.5f);
                path.close();
                canvas.drawPath(path, strokePaint);
                path.reset();
                path.moveTo(3.5f, 13f);
                path.lineTo(12f, 17.5f);
                path.lineTo(20.5f, 13f);
                canvas.drawPath(path, strokePaint);
                path.reset();
                path.moveTo(3.5f, 16.5f);
                path.lineTo(12f, 21f);
                path.lineTo(20.5f, 16.5f);
                canvas.drawPath(path, strokePaint);
                break;

            case "target":
                canvas.drawCircle(12f, 12f, 8.8f, strokePaint);
                canvas.drawCircle(12f, 12f, 4.8f, strokePaint);
                canvas.drawCircle(12f, 12f, 1.5f, fillPaint);
                break;

            case "lock":
                rect.set(5.5f, 10.5f, 18.5f, 20f);
                canvas.drawRoundRect(rect, 2f, 2f, strokePaint);
                rect.set(8f, 4.5f, 16f, 13f);
                canvas.drawArc(rect, 180f, 180f, false, strokePaint);
                break;

            case "eye_off":
                path.reset();
                path.moveTo(3f, 12f);
                path.quadTo(12f, 5f, 21f, 12f);
                path.quadTo(12f, 19f, 3f, 12f);
                canvas.drawPath(path, strokePaint);
                canvas.drawLine(4.5f, 4.5f, 19.5f, 19.5f, strokePaint);
                break;

            case "eye":
                path.reset();
                path.moveTo(3f, 12f);
                path.quadTo(12f, 5f, 21f, 12f);
                path.quadTo(12f, 19f, 3f, 12f);
                canvas.drawPath(path, strokePaint);
                canvas.drawCircle(12f, 12f, 2.5f, strokePaint);
                break;

            case "list":
            case "align_left":
                canvas.drawLine(4.5f, 6.5f, 19.5f, 6.5f, strokePaint);
                canvas.drawLine(4.5f, 12f, 16.5f, 12f, strokePaint);
                canvas.drawLine(4.5f, 17.5f, 13.5f, 17.5f, strokePaint);
                break;

            case "send":
                path.reset();
                path.moveTo(20.5f, 3.5f);
                path.lineTo(10.5f, 13.5f);
                path.moveTo(20.5f, 3.5f);
                path.lineTo(14f, 20.5f);
                path.lineTo(10.5f, 13.5f);
                path.lineTo(3.5f, 10f);
                path.close();
                canvas.drawPath(path, strokePaint);
                break;

            case "heart":
                path.reset();
                path.moveTo(12f, 19.8f);
                path.cubicTo(4f, 14.2f, 3.5f, 8.2f, 7.2f, 5.8f);
                path.cubicTo(9.5f, 4.3f, 11.4f, 5.8f, 12f, 7.2f);
                path.cubicTo(12.6f, 5.8f, 14.5f, 4.3f, 16.8f, 5.8f);
                path.cubicTo(20.5f, 8.2f, 20f, 14.2f, 12f, 19.8f);
                canvas.drawPath(path, strokePaint);
                break;

            case "message_square":
                path.reset();
                path.moveTo(4.5f, 4.5f);
                path.lineTo(19.5f, 4.5f);
                path.lineTo(19.5f, 16.5f);
                path.lineTo(9.5f, 16.5f);
                path.lineTo(5f, 20f);
                path.lineTo(5f, 16.5f);
                path.lineTo(4.5f, 16.5f);
                path.close();
                canvas.drawPath(path, strokePaint);
                break;

            case "pause_circle":
                canvas.drawCircle(12f, 12f, 8.8f, strokePaint);
                canvas.drawLine(9.5f, 8.5f, 9.5f, 15.5f, strokePaint);
                canvas.drawLine(14.5f, 8.5f, 14.5f, 15.5f, strokePaint);
                break;

            case "rewind":
                path.reset();
                path.moveTo(11.5f, 6.5f);
                path.lineTo(4.5f, 12f);
                path.lineTo(11.5f, 17.5f);
                path.close();
                path.moveTo(19.5f, 6.5f);
                path.lineTo(12.5f, 12f);
                path.lineTo(19.5f, 17.5f);
                path.close();
                canvas.drawPath(path, strokePaint);
                break;

            case "bell":
                path.reset();
                path.moveTo(6f, 16.5f);
                path.lineTo(18f, 16.5f);
                path.cubicTo(16.8f, 14.8f, 17f, 10f, 17f, 9f);
                path.cubicTo(17f, 6f, 14.8f, 4f, 12f, 4f);
                path.cubicTo(9.2f, 4f, 7f, 6f, 7f, 9f);
                path.cubicTo(7f, 10f, 7.2f, 14.8f, 6f, 16.5f);
                canvas.drawPath(path, strokePaint);
                canvas.drawLine(10.5f, 19.8f, 13.5f, 19.8f, strokePaint);
                break;

            case "copy":
                rect.set(8.5f, 8.5f, 19.5f, 19.5f);
                canvas.drawRoundRect(rect, 2f, 2f, strokePaint);
                path.reset();
                path.moveTo(6.5f, 15.5f);
                path.lineTo(4.5f, 15.5f);
                path.lineTo(4.5f, 4.5f);
                path.lineTo(15.5f, 4.5f);
                path.lineTo(15.5f, 6.5f);
                canvas.drawPath(path, strokePaint);
                break;

            case "sunset":
                canvas.drawLine(3.5f, 17.5f, 20.5f, 17.5f, strokePaint);
                rect.set(7f, 11.5f, 17f, 21.5f);
                canvas.drawArc(rect, 180f, 180f, false, strokePaint);
                canvas.drawLine(12f, 4.5f, 12f, 8.5f, strokePaint);
                break;

            case "sparkles":
            default:
                // 4-point Daylight AI sparkle
                path.reset();
                path.moveTo(12f, 2.8f);
                path.quadTo(12.6f, 11.4f, 21.2f, 12f);
                path.quadTo(12.6f, 12.6f, 12f, 21.2f);
                path.quadTo(11.4f, 12.6f, 2.8f, 12f);
                path.quadTo(11.4f, 11.4f, 12f, 2.8f);
                path.close();
                canvas.drawPath(path, strokePaint);
                break;
        }

        canvas.restore();
    }
}
