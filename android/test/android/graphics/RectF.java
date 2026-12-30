package android.graphics;

/**
 * Pure-Java RectF shim strictly for desktop JVM unit tests (replaces android.jar stubs).
 * Never compiled into the Android APK.
 */
public class RectF {
    public float left;
    public float top;
    public float right;
    public float bottom;

    public RectF() {}

    public RectF(float left, float top, float right, float bottom) {
        this.left = left;
        this.top = top;
        this.right = right;
        this.bottom = bottom;
    }

    public RectF(RectF r) {
        if (r != null) {
            this.left = r.left;
            this.top = r.top;
            this.right = r.right;
            this.bottom = r.bottom;
        }
    }

    public void set(float left, float top, float right, float bottom) {
        this.left = left;
        this.top = top;
        this.right = right;
        this.bottom = bottom;
    }

    public void set(RectF src) {
        this.left = src.left;
        this.top = src.top;
        this.right = src.right;
        this.bottom = src.bottom;
    }

    public void setEmpty() {
        left = right = top = bottom = 0f;
    }

    public boolean isEmpty() {
        return left >= right || top >= bottom;
    }

    public float width() {
        return right - left;
    }

    public float height() {
        return bottom - top;
    }

    public float centerX() {
        return (left + right) * 0.5f;
    }

    public float centerY() {
        return (top + bottom) * 0.5f;
    }

    public void union(RectF r) {
        if (r == null) return;
        if (r.left < this.left) this.left = r.left;
        if (r.top < this.top) this.top = r.top;
        if (r.right > this.right) this.right = r.right;
        if (r.bottom > this.bottom) this.bottom = r.bottom;
    }

    public void union(float x, float y) {
        if (x < this.left) this.left = x;
        else if (x > this.right) this.right = x;
        if (y < this.top) this.top = y;
        else if (y > this.bottom) this.bottom = y;
    }

    public boolean contains(float x, float y) {
        return left < right && top < bottom && x >= left && x < right && y >= top && y < bottom;
    }

    public static boolean intersects(RectF a, RectF b) {
        return a.left < b.right && b.left < a.right && a.top < b.bottom && b.top < a.bottom;
    }
}
