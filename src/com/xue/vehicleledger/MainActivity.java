package com.xue.vehicleledger;

import android.app.Activity;
import android.app.DatePickerDialog;
import android.app.Dialog;
import android.content.Intent;
import android.content.res.Configuration;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.os.Build;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.hardware.biometrics.BiometricManager;
import android.hardware.biometrics.BiometricPrompt;
import java.security.MessageDigest;
import java.security.SecureRandom;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.animation.PathInterpolator;
import android.util.Base64;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.inputmethod.EditorInfo;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.animation.ArgbEvaluator;
import android.animation.ValueAnimator;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.util.Calendar;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.text.DecimalFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    private static final DecimalFormat MONEY = new DecimalFormat("#,##0.##");
    // iOS system palette

    private static final int BLUE = Color.rgb(0, 122, 255);
    private static final int GREEN = Color.rgb(52, 199, 89);
    private static final int GREEN_DARK = Color.rgb(74, 222, 128);
    private static final int RED = Color.rgb(255, 59, 48);
    private static final int ORANGE = Color.rgb(255, 149, 0);
    private static final int PURPLE = Color.rgb(175, 82, 222);

    private final Handler main = new Handler(Looper.getMainLooper());
    // One shared IO thread for sync/Excel (a fresh executor per call
    // leaked a thread every upload/download/export/import).
    private final ExecutorService ioExecutor = Executors.newSingleThreadExecutor();
    private final ExecutorService syncExecutor = Executors.newSingleThreadExecutor();
    // Typeface.create() hits the font stack; cache both weights once
    // instead of per TextView (hundreds per list rebuild).
    private static final Typeface TYPEFACE_BOLD =
            Typeface.create("sans-serif-medium", Typeface.BOLD);
    private float density = 1f;
    private float scaledDensity = 1f;
    private int touchSlopPx = 24;
    private int swipeDeleteWPx = 0;
    private int swipeRubberWPx = 0;
    private int cardPadHPx = 0;
    private int cardPadVPx = 0;
    private int drawerWidthCachedPx = 0;
    private long dataRevision = 0;
    private String lastRefreshSignature = null;
    private Runnable searchRefreshRunnable;
    private String lastSearchCircleStyleKey = null;
    private final int[] tmpLoc = new int[2];
    private JSONObject data;
    private LinearLayout listBox;
    private TextView grandTotalView, grandTotalUnitView, breakdownView, profitView, occupiedView, soldView, countPill;
    private TextView theoryProfitView, actualProfitView, diffView, livingHintView;
    private TextView balanceWechat, balanceAlipay, balanceBank, totalBalanceView, statusView;
    private EditText ownerInput, repoInput, tokenInput;
    // Auto sync state
    private boolean autoSyncEnabled = true;
    private boolean suppressAutoSync = false;
    private boolean autoSyncInFlight = false;
    private boolean conflictPromptShowing = false;
    private int autoSyncRetryStep = 0;
    private long lastAutoCheckAt = 0;
    private Runnable autoUploadRunnable;
    private Runnable autoRetryRunnable;
    // App lock state
    private View lockOverlay;
    private View lockBioPage;
    private View lockPinPage;
    private LinearLayout pinDotsBox;
    private TextView lockHintView;
    private String pinEntry = "";
    private int pinAttempts = 0;
    private long pinLockoutUntil = 0;
    private long lastBackgroundAt = 0;
    private boolean lockPendingOnResume = false;
    private CancellationSignal biometricCancel;
    private SharedPreferences prefs;
    private FrameLayout drawerOverlay;
    private View drawerScrim;
    private LinearLayout drawerPanel;
    private View drawerEdgeShadow;
    private View drawerEdgeLine;
    private ScrollView drawerScroll;
    private TextView drawerAccountName, drawerAccountSub;
    private TextView homeTitle, drawerLedgerLabel;
    private TextView sidebarTotalView;
    private boolean tabletMode = false;
    private int sidebarWidthPx = 0;
    private PageFrameLayout pageContainer;
    private float pageProgress = 0f; // 0 home, 1 sub-page fully entered
    private ValueAnimator pageAnimator;
    private boolean pageDragging = false;
    private boolean pageDragCandidate = false;
    private boolean pageExiting = false;
    private float dragStartPageProgress = 1f;
    private int screenWidthPx = 0;
    private int pageWidthPx = 0; // full window width: sub-pages are full-screen even on tablets
    private ScrollView homeScroll;
    private ScrollView summaryScroll;
    private ScrollView pageScroll;
    private FrameLayout rootFrame;
    private boolean suppressBuildFade = false;
    private boolean themeExpanded = false;
    private LinearLayout dockBar;
    private TextView fabPlus;
    private MainFrameLayout mainWrap;
    private FrameShadowView mainFrameShadow;
    private View mainScrim;
    private View drawerBackdrop;
    private boolean dockHidden = false; // dock suppressed (drawer/page)
    private boolean dockCompact = false; // morphed into + circle
    private float drawerProgress = 0f;
    private ValueAnimator drawerAnimator;
    private VelocityTracker velocityTracker;
    private boolean drawerDragging = false;
    private boolean dragCandidate = false;
    private float dragStartProgress = 0f;
    private int lastScrollY = 0;
    private int currentPage = 0; // 0 home, 1 sync/account, 2 settings
    private float touchDownX, touchDownY;
    private long touchDownTime;
    private boolean drawerOpen = false;
    private String searchQuery = "";
    private int filterIndex = 0; // 0 all, 1 unsold, 2 sold
    private TextView[] segButtons;
    private FrameLayout nightSegContainer;
    private View nightSegThumb;
    private TextView[] nightSegButtons;
    private boolean nightSegAnimating = false;
    private FrameLayout segContainer;
    private View segThumb;
    private EditText searchInput;
    private TextView searchClear;
    private FrameLayout headerBar;
    private FrameLayout searchBar;
    private LinearLayout searchExpanded;
    private SearchIconView searchCircle;
    private boolean searchCompact = false;
    private ValueAnimator searchAnimator;
    // Search morph is ONE progress value (0 = expanded pill, 1 = circle)
    // driven by a single animator that is always retargeted from the
    // current progress. Reversing mid-animation therefore continues
    // smoothly from wherever the pill is, instead of cancelling and
    // restarting competing width/alpha/scale animators (the old design,
    // whose stale end-listeners could null the new animator's reference
    // and snap visibility, leaving the pill frozen half-expanded).
    private float searchProgress = 0f;
    private int searchAnimGen = 0;
    private int scrollMorphAccum = 0; // signed hysteresis accumulator
    private int lastFilterIndex = -1;
    // Horizontal tab swipe: starts on the segmented bar or on non-card
    // list area (summary card / month labels / gaps / empty card).
    // Card touches keep swipe-left-delete and right-swipe drawer.
    private boolean tabSwipeCandidate = false;
    private boolean tabSwipeDragging = false;
    private boolean tabSwipeAnimating = false;
    private boolean gestureVerticalLocked = false;
    private boolean downRowWasOpen = false;
    private View firstMatchView;
    private Runnable searchScrollRunnable;
    // Swipe-to-delete state (one row open at a time). ONE layer only:
    // there is no card sliding over a separate delete button. Each row
    // is a single rounded-rect silhouette; swiping left stretches a red
    // 删除 segment out of the card's own right edge while the glass
    // portion (and the content inside it) compresses, so the outline
    // fits perfectly by construction at every reveal amount.
    private static class SwipeRow {
        StretchRowLayout row; View content; JSONObject vehicle;
        float reveal = 0f;          // current red-segment width, px
        float lastTapX = -1f;       // tap position for delete hit-testing
        int lastContentPadRight = -1;
        boolean deleteExposed = false;
        ValueAnimator animator;
        SwipeRow(StretchRowLayout r, View c, JSONObject v) {
            row = r; content = c; vehicle = v;
        }
    }

    /** Single-shape vehicle row. The whole row is drawn as ONE rounded
        rect: glass gradient on the left, and — as reveal grows — a red
        segment stretched from the right edge of that same shape, with
        删除 centred in it. Content is clipped to the glass portion and
        its right padding grows with the reveal, so it compresses left
        instead of running under the red. No second layer, no seam. */
    private class StretchRowLayout extends FrameLayout {
        private final Path silhouette = new Path();
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint.FontMetrics fm = new Paint.FontMetrics();
        private final RectF rect = new RectF();
        private final RectF outlineRect = new RectF();
        private final int[] glassColors = glassOpaqueColors();
        private final float radiusPx = dp(26);
        private final float strokePx = Math.max(1f, dp(1));
        private final float labelAlphaSpanPx = dp(34);
        private float baselineOffset = 0f;
        private Shader glassShader;
        private float revealPx = 0f;
        // Measure cache: a layout request anywhere in the scroll content
        // re-measures the whole 44-row list. Rows whose width is unchanged
        // and which were last measured shut (normal padding) return their
        // cached size without re-measuring their subtree, so only the one
        // row being swiped/animated pays measure cost per frame.
        private int cachedW = -1;
        private int cachedH = -1;
        private float measuredRevealPx = -1f;

        StretchRowLayout() {
            super(MainActivity.this);
            setWillNotDraw(false);
            textPaint.setColor(Color.WHITE);
            textPaint.setTextAlign(Paint.Align.CENTER);
            textPaint.setTypeface(TYPEFACE_BOLD);
            textPaint.setTextSize(16f * scaledDensity);
            textPaint.getFontMetrics(fm);
            baselineOffset = -(fm.ascent + fm.descent) / 2f;
        }

        void setRevealPx(float reveal) {
            reveal = Math.max(0f, reveal);
            if (reveal == revealPx) return;
            revealPx = reveal;
            invalidate();
        }

        @Override protected void onMeasure(int wSpec, int hSpec) {
            if (cachedH > 0
                    && MeasureSpec.getMode(wSpec) == MeasureSpec.EXACTLY
                    && MeasureSpec.getSize(wSpec) == cachedW
                    && revealPx == 0f && measuredRevealPx == 0f
                    && (MeasureSpec.getMode(hSpec) != MeasureSpec.EXACTLY
                        || MeasureSpec.getSize(hSpec) == cachedH)) {
                setMeasuredDimension(cachedW, cachedH);
                return;
            }
            super.onMeasure(wSpec, hSpec);
            cachedW = getMeasuredWidth();
            cachedH = getMeasuredHeight();
            measuredRevealPx = revealPx;
        }

        @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
            super.onSizeChanged(w, h, ow, oh);
            silhouette.reset();
            rect.set(0, 0, w, h);
            silhouette.addRoundRect(rect, radiusPx, radiusPx, Path.Direction.CW);
            float inset = strokePx / 2f;
            outlineRect.set(inset, inset, w - inset, h - inset);
            // Gradient shader built once per size, not per draw frame.
            glassShader = new LinearGradient(0, 0, w, h,
                    glassColors, null, Shader.TileMode.CLAMP);
        }

        @Override protected void dispatchDraw(Canvas canvas) {
            int w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) { super.dispatchDraw(canvas); return; }
            drawSurface(canvas, w, h);
            if (revealPx > 0.5f) {
                // Content lives only in the glass portion of the one shape.
                int childSave = canvas.save();
                canvas.clipRect(0, 0, Math.max(0f, w - revealPx), h);
                super.dispatchDraw(canvas);
                canvas.restoreToCount(childSave);
                drawDeleteLabel(canvas, w, h);
            } else {
                // Shut rows (the common case while scrolling) draw with no
                // clipPath at all: the surface is a filled round-rect path
                // and content sits inside padding, clear of the corners.
                super.dispatchDraw(canvas);
            }
        }

        private void drawSurface(Canvas canvas, int w, int h) {
            // Glass portion: same near-opaque gradient as before, painted
            // as part of the single silhouette.
            paint.setStyle(Paint.Style.FILL);
            paint.setShader(glassShader);
            canvas.drawPath(silhouette, paint);
            paint.setShader(null);
            // Red segment stretched from the right edge of the same shape;
            // clipped to the silhouette so it takes the card's exact right
            // corners. Only the one open/dragging row pays for clipPath.
            if (revealPx > 0.5f) {
                float p = clamp01(revealPx / swipeDeleteWidth());
                float over = clamp01((revealPx - swipeDeleteWidth())
                        / Math.max(1f, swipeRubberMax()));
                int deep = Color.rgb(196, 38, 34);
                int bright = Color.rgb(255, 84, 70);
                paint.setColor(lerpColor(lerpColor(deep, RED, p), bright, over * 0.8f));
                int save = canvas.save();
                canvas.clipPath(silhouette);
                canvas.drawRect(w - revealPx, 0, w, h, paint);
                canvas.restoreToCount(save);
            }
            // One hairline outline around the whole silhouette.
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(strokePx);
            paint.setColor(isLight() ? Color.argb(200,216,216,222) : Color.argb(86, 255, 255, 255));
            canvas.drawRoundRect(outlineRect,
                    radiusPx - strokePx / 2f, radiusPx - strokePx / 2f, paint);
            paint.setStyle(Paint.Style.FILL);
        }

        private void drawDeleteLabel(Canvas canvas, int w, int h) {
            float p = clamp01(revealPx / swipeDeleteWidth());
            float over = clamp01((revealPx - swipeDeleteWidth())
                    / Math.max(1f, swipeRubberMax()));
            float grow = 1f - (1f - p) * (1f - p); // ease-out, as v2.2
            float scale = 0.55f + 0.45f * grow + 0.06f * over;
            textPaint.setAlpha(Math.round(255f * clamp01(revealPx / labelAlphaSpanPx)));
            int save = canvas.save();
            // Centred in the stretched red segment at all times.
            canvas.translate(w - revealPx / 2f, h / 2f);
            canvas.scale(scale, scale);
            canvas.drawText("删除", 0, baselineOffset, textPaint);
            canvas.restoreToCount(save);
        }
    }
    private final List<SwipeRow> swipeRows = new ArrayList<>();
    private SwipeRow openSwipeRow;
    private SwipeRow downSwipeRow;
    private SwipeRow draggingSwipeRow;
    private float swipeStartReveal = 0f;
    private boolean swallowTap = false;
    // Silky iOS-like easing curves
    private static final PathInterpolator EASE_OUT = new PathInterpolator(0.22f, 1f, 0.36f, 1f);
    private static final PathInterpolator EASE_IN_OUT = new PathInterpolator(0.42f, 0f, 0.18f, 1f);
    private int themeIndex = 0;
    // Effective night state used by all color helpers.
    private boolean nightMode = false;
    // 0 = 关闭, 1 = 开启, 2 = 自动（跟随系统深色模式）
    private int nightModeSetting = 0;
    private boolean splashPending = true;
    private View splashOverlay;
    private Runnable splashDismissRunnable;
    private static final int REQ_EXPORT_EXCEL = 4101;
    private static final int REQ_IMPORT_EXCEL = 4102;
    private static final String XLSX_MIME =
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

    // Theme palettes: name, accent, gradient(top,mid,bottom), glows(4)
    private static final String[] THEME_NAMES = {"iOS 蓝", "翡翠绿", "暖橙", "紫罗兰", "玫瑰粉", "深海青",
            "纯色·黑", "纯色·白", "纯色·蓝", "纯色·绿", "纯色·灰"};
    private static final int[] THEME_ACCENT = {
            Color.rgb(0, 122, 255), Color.rgb(0, 168, 107), Color.rgb(255, 140, 0),
            Color.rgb(175, 82, 222), Color.rgb(255, 45, 85), Color.rgb(0, 150, 178),
            Color.rgb(242, 242, 247), Color.rgb(0, 122, 255), Color.rgb(47, 124, 246),
            Color.rgb(18, 183, 106), Color.rgb(232, 234, 240)};
    private static final int[][] THEME_GRADIENT = {
            {Color.rgb(24,32,74), Color.rgb(38,34,92), Color.rgb(18,20,52)},
            {Color.rgb(12,52,58), Color.rgb(18,64,66), Color.rgb(10,34,48)},
            {Color.rgb(64,36,54), Color.rgb(84,42,52), Color.rgb(34,24,58)},
            {Color.rgb(48,28,92), Color.rgb(66,34,110), Color.rgb(26,20,64)},
            {Color.rgb(74,28,66), Color.rgb(96,36,78), Color.rgb(36,24,72)},
            {Color.rgb(14,54,78), Color.rgb(20,70,96), Color.rgb(14,32,62)},
            {Color.rgb(0,0,0), Color.rgb(0,0,0), Color.rgb(0,0,0)},
            {Color.rgb(242,242,247), Color.rgb(242,242,247), Color.rgb(242,242,247)},
            {Color.rgb(11,61,145), Color.rgb(11,61,145), Color.rgb(11,61,145)},
            {Color.rgb(11,79,58), Color.rgb(11,79,58), Color.rgb(11,79,58)},
            {Color.rgb(58,58,60), Color.rgb(58,58,60), Color.rgb(58,58,60)}};
    private static final int[][] THEME_GLOWS = {
            {Color.argb(150,70,110,255), Color.argb(120,150,80,255), Color.argb(110,255,70,140), Color.argb(100,60,200,255)},
            {Color.argb(140,40,200,160), Color.argb(110,60,220,190), Color.argb(100,255,180,90), Color.argb(90,70,160,255)},
            {Color.argb(150,255,140,70), Color.argb(120,255,90,120), Color.argb(110,200,90,255), Color.argb(90,255,190,90)},
            {Color.argb(150,170,90,255), Color.argb(120,230,90,220), Color.argb(110,90,120,255), Color.argb(90,255,120,190)},
            {Color.argb(150,255,80,140), Color.argb(120,255,110,180), Color.argb(110,170,90,255), Color.argb(90,255,170,120)},
            {Color.argb(150,50,180,230), Color.argb(120,60,220,210), Color.argb(110,110,120,255), Color.argb(90,90,230,190)},
            {0,0,0,0}, {0,0,0,0}, {0,0,0,0}, {0,0,0,0}, {0,0,0,0}};

    private int accent() { return THEME_ACCENT[themeIndex]; }
    /** Foreground that stays elegant on the accent fill. 纯色·黑/灰 use a
        silver-white primary (like iOS dark-mode buttons) with near-black
        text instead of the old muddy mid-gray fill with white text. */
    private int onAccent() { return fgOn(accent()); }
    private int fgOn(int bg) {
        double lum = (0.299 * Color.red(bg) + 0.587 * Color.green(bg)
                + 0.114 * Color.blue(bg)) / 255.0;
        return lum > 0.62 ? Color.rgb(24, 26, 32) : Color.WHITE;
    }
    private boolean isSolid() { return themeIndex >= 6; }
    private boolean isLight() { return themeIndex == 7 && !nightMode; }
    /** Category colors stay distinct in every theme: 在售 is orange,
        借款 is purple, and 应收 is rose. The light-theme variants are
        deeper so badges and amounts remain legible on white cards. */
    private int receivableColor() {
        return isLight() ? Color.rgb(205, 24, 78)
                : Color.rgb(255, 92, 122);
    }
    private int loanColor() {
        return isLight() ? Color.rgb(142, 68, 173)
                : Color.rgb(199, 125, 255);
    }
    private int withAlpha(int color, int alpha) {
        return Color.argb(alpha, Color.red(color), Color.green(color),
                Color.blue(color));
    }
    private int label() { return isLight() ? Color.rgb(28,28,30) : Color.WHITE; }
    private int secondary() { return isLight() ? Color.argb(170,60,60,67)
            : Color.argb(178, 235, 238, 255); }
    private int tertiary() { return isLight() ? Color.argb(120,60,60,67)
            : Color.argb(128, 220, 226, 255); }
    private int hairlineColor() { return isLight() ? Color.argb(170,216,216,222)
            : Color.argb(42, 255, 255, 255); }
    private int solidCard() {
        if (nightMode) return Color.rgb(22,22,26);
        switch (themeIndex) {
            case 6: return Color.rgb(28,28,30);
            case 7: return Color.WHITE;
            case 8: return Color.rgb(18,74,173);
            case 9: return Color.rgb(18,97,73);
            default: return Color.rgb(72,72,74);
        }
    }
    private int solidBorder() {
        if (nightMode) return Color.rgb(44,44,50);
        switch (themeIndex) {
            case 6: return Color.rgb(56,56,58);
            case 7: return Color.rgb(216,216,222);
            case 8: return Color.rgb(47,111,208);
            case 9: return Color.rgb(42,133,101);
            default: return Color.rgb(99,99,102);
        }
    }
    private int dimmed(int c, float f) {
        return Color.rgb(Math.round(Color.red(c)*f),
                Math.round(Color.green(c)*f), Math.round(Color.blue(c)*f));
    }
    /** Effective background stops: night mode crushes any theme to
        near-black with a whisper of its hue. */
    private int[] bgGradient() {
        int[] g = THEME_GRADIENT[themeIndex];
        if (!nightMode) return g;
        if (isLight() || themeIndex == 7)
            return new int[]{Color.rgb(8,8,12), Color.rgb(10,10,14), Color.rgb(6,6,10)};
        return new int[]{dimmed(g[0],0.16f), dimmed(g[1],0.14f), dimmed(g[2],0.12f)};
    }
    private int accentAlpha(int a) { int c = accent(); return Color.argb(a, Color.red(c), Color.green(c), Color.blue(c)); }

    private boolean computeNightMode() {
        if (nightModeSetting == 1) return true;
        if (nightModeSetting != 2) return false;
        int uiNight = getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK;
        if (uiNight == Configuration.UI_MODE_NIGHT_YES) return true;
        if (uiNight == Configuration.UI_MODE_NIGHT_NO) return false;
        // System did not report a night state: fall back to local time.
        int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        return hour >= 19 || hour < 7;
    }

    /** Re-evaluate 自动黑夜模式 (system change / returning to the app)
        and crossfade in place only if the effective state changed. */
    private void refreshAutoNightMode() {
        if (nightModeSetting != 2 || rootFrame == null) return;
        boolean effective = computeNightMode();
        if (effective == nightMode) return;
        rebuildWithCrossfade(() -> nightMode = effective);
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshAutoNightMode();
        maybeShowAppLock();
        autoSyncOnResume();
    }

    @Override
    protected void onPause() {
        super.onPause();
        lastBackgroundAt = System.currentTimeMillis();
    }

    /** Tablet layout breakpoint: >=600dp window width gets the
        two-pane layout (summary left ~340-380dp, single-column
        vehicle list right, menu back to a right-swipe drawer
        overlay); phones keep the single column + swipe drawer. */
    private int windowWidthDp() {
        return Math.round(getResources().getDisplayMetrics().widthPixels
                / Math.max(0.1f, density));
    }
    private int sidebarWidthForWindow() {
        int w = windowWidthDp();
        if (w >= 1100) return dp(380);
        if (w >= 840) return dp(360);
        if (w >= 600) return dp(340);
        return 0;
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        // Rotation / split-screen resize crossing a breakpoint:
        // rebuild in the new layout, preserving page and scroll.
        int newSidebar = sidebarWidthForWindow();
        if ((newSidebar > 0) != tabletMode || newSidebar != sidebarWidthPx) {
            final int homeY = homeScroll != null ? homeScroll.getScrollY() : 0;
            final int summaryY = summaryScroll != null ? summaryScroll.getScrollY() : 0;
            final int pageY = pageScroll != null ? pageScroll.getScrollY() : 0;
            drawerProgress = 0f;
            drawerOpen = false;
            suppressBuildFade = true;
            buildUi();
            refresh();
            suppressBuildFade = false;
            if (rootFrame != null) rootFrame.post(() -> {
                if (homeScroll != null) homeScroll.scrollTo(0, homeY);
                if (summaryScroll != null) summaryScroll.scrollTo(0, summaryY);
                if (pageScroll != null) pageScroll.scrollTo(0, pageY);
            });
        }
        refreshAutoNightMode();
    }

    /**
     * Appearance change without a visible page refresh: snapshot the
     * current frame, rebuild the (color-baked) view tree underneath at
     * the same page / scroll positions / expansion state, then fade
     * the snapshot out. The user sees a smooth crossfade, never a
     * reload, flash, or scroll jump.
     */
    private void rebuildWithCrossfade(Runnable mutate) {
        Bitmap snapshot = null;
        if (rootFrame != null && rootFrame.getWidth() > 0
                && rootFrame.getHeight() > 0) {
            try {
                snapshot = Bitmap.createBitmap(rootFrame.getWidth(),
                        rootFrame.getHeight(), Bitmap.Config.ARGB_8888);
                rootFrame.draw(new Canvas(snapshot));
            } catch (Exception ignored) { snapshot = null; }
        }
        final int homeY = homeScroll != null ? homeScroll.getScrollY() : 0;
        final int summaryY = summaryScroll != null ? summaryScroll.getScrollY() : 0;
        final int pageY = pageScroll != null ? pageScroll.getScrollY() : 0;
        final int drawerY = drawerScroll != null ? drawerScroll.getScrollY() : 0;
        final float savedDrawerProgress = drawerProgress;
        if (mutate != null) mutate.run();
        suppressBuildFade = true;
        buildUi();
        refresh();
        suppressBuildFade = false;
        if (savedDrawerProgress > 0f) applyDrawerProgress(savedDrawerProgress);
        final Bitmap snap = snapshot;
        if (rootFrame != null) {
            rootFrame.post(() -> {
                if (homeScroll != null) homeScroll.scrollTo(0, homeY);
                if (summaryScroll != null) summaryScroll.scrollTo(0, summaryY);
                if (pageScroll != null) pageScroll.scrollTo(0, pageY);
                if (drawerScroll != null) drawerScroll.scrollTo(0, drawerY);
                if (snap == null) return;
                ImageView overlay = new ImageView(this);
                overlay.setImageBitmap(snap);
                overlay.setScaleType(ImageView.ScaleType.FIT_XY);
                rootFrame.addView(overlay, new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT));
                overlay.animate().alpha(0f).setDuration(300)
                        .setInterpolator(EASE_OUT)
                        .withEndAction(() -> {
                            if (overlay.getParent() != null)
                                ((ViewGroup) overlay.getParent()).removeView(overlay);
                            snap.recycle();
                        }).start();
            });
        } else if (snap != null) {
            snap.recycle();
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        density = getResources().getDisplayMetrics().density;
        scaledDensity = getResources().getDisplayMetrics().scaledDensity;
        touchSlopPx = dp(8);
        swipeDeleteWPx = dp(76);
        swipeRubberWPx = dp(12);
        cardPadHPx = dp(20);
        cardPadVPx = dp(16);
        prefs = getSharedPreferences("settings", MODE_PRIVATE);
        themeIndex = Math.max(0, Math.min(THEME_NAMES.length - 1, prefs.getInt("theme", 0)));
        // Migrate the old boolean 黑夜模式 switch to the 3-way setting.
        nightModeSetting = prefs.contains("nightModeSetting")
                ? Math.max(0, Math.min(2, prefs.getInt("nightModeSetting", 0)))
                : (prefs.getBoolean("nightMode", false) ? 1 : 0);
        nightMode = computeNightMode();
        data = loadLocal();
        autoSyncEnabled = prefs.getBoolean("autoSync", true);
        lockPendingOnResume = prefs.getBoolean("appLock", false)
                && !prefs.getString("pinHash", "").isEmpty();
        buildUi();
        refresh();
        main.postDelayed(this::autoSyncOnResume, 1200);
    }

    // ---------- data (unchanged format) ----------
    private JSONObject emptyData() {
        try {
            JSONObject d = new JSONObject();
            d.put("version", 2);
            d.put("updatedAt", 0L);
            JSONObject ledger = newLedger("生意账本");
            JSONArray ledgers = new JSONArray();
            ledgers.put(ledger);
            d.put("ledgers", ledgers);
            d.put("currentLedgerId", ledger.optString("id"));
            return d;
        } catch (Exception e) { throw new RuntimeException(e); }
    }

    private JSONObject newLedger(String name) {
        try {
            JSONObject ledger = new JSONObject();
            ledger.put("id", UUID.randomUUID().toString());
            ledger.put("name", name);
            JSONObject b = new JSONObject();
            b.put("wechat", 0); b.put("alipay", 0); b.put("bank", 0);
            ledger.put("balances", b);
            ledger.put("totalBalance", 0);
            ledger.put("vehicles", new JSONArray());
            ledger.put("livingEntries", new JSONArray());
            return ledger;
        } catch (Exception e) { throw new RuntimeException(e); }
    }

    private File dataFile() { return new File(getFilesDir(), "data.json"); }

    private JSONObject loadLocal() {
        try {
            File f = dataFile();
            if (!f.exists()) return emptyData();
            byte[] buf = new byte[(int) f.length()];
            try (FileInputStream in = new FileInputStream(f)) {
                int off = 0, n;
                while ((n = in.read(buf, off, buf.length - off)) > 0) off += n;
            }
            return normalize(new JSONObject(new String(buf, StandardCharsets.UTF_8)));
        } catch (Exception e) {
            return emptyData();
        }
    }

    /** Accept BOTH formats:
        v1 (old single ledger): {balances, vehicles, updatedAt}
        v2 (multi-ledger):     {ledgers:[{id,name,balances,vehicles,
                                 livingEntries,lastReconcile,
                                 manualActualProfit}],
                                 currentLedgerId, updatedAt}
        livingEntries/lastReconcile are optional (added v2.7) and
        manualActualProfit is optional (added v3.2); old data
        without them loads unchanged. v1 migrates into one default
        ledger with no data loss. */
    private JSONObject normalize(JSONObject d) throws Exception {
        if (!d.has("updatedAt")) d.put("updatedAt", 0L);
        JSONArray ledgers = d.optJSONArray("ledgers");
        if (ledgers == null || ledgers.length() == 0) {
            // Migrate old single-ledger format.
            JSONObject ledger = new JSONObject();
            ledger.put("id", "default");
            ledger.put("name", "生意账本");
            ledger.put("balances", d.optJSONObject("balances") != null
                    ? d.optJSONObject("balances") : new JSONObject());
            ledger.put("vehicles", d.optJSONArray("vehicles") != null
                    ? d.optJSONArray("vehicles") : new JSONArray());
            if (d.has("totalBalance")) ledger.put("totalBalance", d.opt("totalBalance"));
            ledgers = new JSONArray();
            ledgers.put(ledger);
            d.put("ledgers", ledgers);
            d.put("currentLedgerId", "default");
        }
        d.remove("balances");
        d.remove("vehicles");
        d.remove("totalBalance");
        String currentId = d.optString("currentLedgerId", "");
        boolean currentValid = false;
        for (int i = 0; i < ledgers.length(); i++) {
            JSONObject ledger = ledgers.optJSONObject(i);
            if (ledger == null) continue;
            if (ledger.optString("id", "").isEmpty())
                ledger.put("id", UUID.randomUUID().toString());
            if (ledger.optString("name", "").trim().isEmpty())
                ledger.put("name", "账本 " + (i + 1));
            if (ledger.optJSONObject("balances") == null)
                ledger.put("balances", new JSONObject());
            JSONObject b = ledger.optJSONObject("balances");
            if (!b.has("wechat")) b.put("wechat", 0);
            if (!b.has("alipay")) b.put("alipay", 0);
            if (!b.has("bank")) b.put("bank", 0);
            // 总余额 pool (v5.8): money available for records, deducted/
            // added automatically. Old data migrates to the sum of the
            // three accounts so the grand total is unchanged.
            Object tb = ledger.opt("totalBalance");
            if (!(tb instanceof Number)
                    || Double.isNaN(((Number) tb).doubleValue())
                    || Double.isInfinite(((Number) tb).doubleValue()))
                ledger.put("totalBalance", accountSum(ledger));
            if (ledger.optJSONArray("vehicles") == null)
                ledger.put("vehicles", new JSONArray());
            // Living-expense reconciliation (optional in old data).
            if (ledger.optJSONArray("livingEntries") == null)
                ledger.put("livingEntries", new JSONArray());
            JSONArray living = ledger.optJSONArray("livingEntries");
            for (int j = 0; j < living.length(); j++) {
                JSONObject entry = living.optJSONObject(j);
                if (entry == null) continue;
                if (entry.optString("id", "").isEmpty())
                    entry.put("id", UUID.randomUUID().toString());
                if (!entry.has("date")) entry.put("date", "");
                if (!entry.has("amount")) entry.put("amount", 0);
                if (!entry.has("note")) entry.put("note", "");
            }
            JSONObject rec = ledger.optJSONObject("lastReconcile");
            if (rec != null && (!rec.has("total") || !rec.has("cumulativeProfit")))
                ledger.remove("lastReconcile");
            // Manual 实际收益 override (optional): keep only a finite number.
            if (ledger.has("manualActualProfit")) {
                Object manual = ledger.opt("manualActualProfit");
                if (!(manual instanceof Number)
                        || Double.isNaN(((Number) manual).doubleValue())
                        || Double.isInfinite(((Number) manual).doubleValue()))
                    ledger.remove("manualActualProfit");
            }
            if (ledger.optString("id").equals(currentId)) currentValid = true;
        }
        if (!currentValid) {
            JSONObject first = ledgers.optJSONObject(0);
            d.put("currentLedgerId", first != null ? first.optString("id") : "default");
        }
        d.put("version", 2);
        return d;
    }

    private JSONArray ledgers() {
        JSONArray arr = data != null ? data.optJSONArray("ledgers") : null;
        return arr != null ? arr : new JSONArray();
    }

    private JSONObject currentLedger() {
        JSONArray arr = ledgers();
        String id = data != null ? data.optString("currentLedgerId", "") : "";
        for (int i = 0; i < arr.length(); i++) {
            JSONObject ledger = arr.optJSONObject(i);
            if (ledger != null && ledger.optString("id").equals(id)) return ledger;
        }
        JSONObject first = arr.optJSONObject(0);
        return first != null ? first : newLedger("生意账本");
    }

    private String currentLedgerName() {
        return currentLedger().optString("name", "生意账本");
    }

    private int totalVehicleCount() {
        int n = 0;
        JSONArray arr = ledgers();
        for (int i = 0; i < arr.length(); i++) {
            JSONObject ledger = arr.optJSONObject(i);
            if (ledger != null && ledger.optJSONArray("vehicles") != null)
                n += ledger.optJSONArray("vehicles").length();
        }
        return n;
    }

    private void saveLocal(boolean touch) {
        dataRevision++;
        if (!suppressAutoSync) {
            prefs.edit().putBoolean("pendingSync", true).apply();
            scheduleAutoUpload();
        }
        try {
            if (touch) data.put("updatedAt", System.currentTimeMillis());
            try (FileOutputStream out = new FileOutputStream(dataFile())) {
                // Compact JSON locally (same format, faster to write);
                // the GitHub upload still pretty-prints on its IO thread.
                out.write(data.toString().getBytes(StandardCharsets.UTF_8));
            }
        } catch (Exception e) {
            toast("本地保存失败：" + e.getMessage());
        }
    }

    private JSONArray vehicles() {
        JSONArray arr = currentLedger().optJSONArray("vehicles");
        return arr != null ? arr : new JSONArray();
    }

    private JSONObject balances() {
        JSONObject b = currentLedger().optJSONObject("balances");
        return b != null ? b : new JSONObject();
    }

    private static double accountSum(JSONObject ledger) {
        JSONObject b = ledger == null ? null : ledger.optJSONObject("balances");
        return b == null ? 0 : b.optDouble("wechat", 0)
                + b.optDouble("alipay", 0) + b.optDouble("bank", 0);
    }

    /** 总余额 pool for a ledger; falls back to the three-account sum
        for data that predates the field. */
    private static double totalBalance(JSONObject ledger) {
        if (ledger == null) return 0;
        Object tb = ledger.opt("totalBalance");
        if (tb instanceof Number) {
            double v = ((Number) tb).doubleValue();
            if (!Double.isNaN(v) && !Double.isInfinite(v)) return v;
        }
        return accountSum(ledger);
    }

    private void adjustTotalBalance(double delta) {
        if (delta == 0) return;
        try {
            JSONObject ledger = currentLedger();
            ledger.put("totalBalance", round2(totalBalance(ledger) + delta));
        } catch (Exception ignored) { }
    }

    /** Net cash effect of one record on the 总余额 pool, as if the
        record happened now: buying/lending deducts, selling/
        collecting adds back. Editing applies the delta between the
        old and new effect; deleting reverses it. */
    private static double poolEffect(JSONObject v) {
        if (v == null) return 0;
        double received = hasSale(v) ? v.optDouble("sale", 0) : 0;
        if (isLoan(v)) return received - v.optDouble("purchase", 0);
        if (isReceivable(v))
            return received - (hasCost(v) ? v.optDouble("cost", 0) : 0);
        return received - v.optDouble("purchase", 0)
                - v.optDouble("refurb", 0);
    }

    // ---------- Liquid Glass design helpers ----------
    private int dp(int v) { return Math.round(v * density); }

    private GradientDrawable rounded(int color, float radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.RECTANGLE);
        g.setColor(color);
        g.setCornerRadius(dp(Math.round(radiusDp)));
        return g;
    }

    /** Uniform frosted glass: ONE translucent color over the whole card.
        (A gradient + elevation/clip rendered as an obvious inner white
        rectangle on some devices, so keep the surface flat and even.) */
    private GradientDrawable glass(float radiusDp) {
        if (isSolid() || nightMode) {
            GradientDrawable g = rounded(nightMode && !isSolid()
                    ? Color.argb(215, 20, 20, 26) : solidCard(), radiusDp);
            g.setStroke(Math.max(1, dp(1)), nightMode && !isSolid()
                    ? Color.argb(46, 255, 255, 255) : solidBorder());
            return g;
        }
        // Dark frosted glass: translucent deep surface, accent tint, bright hairline.
        int a = accent();
        int r1 = 34 + Color.red(a) / 6, g1 = 38 + Color.green(a) / 6, b1 = 66 + Color.blue(a) / 5;
        GradientDrawable g = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{Color.argb(168, r1 + 22, g1 + 22, b1 + 26),
                          Color.argb(142, r1, g1, b1),
                          Color.argb(158, r1 + 10, g1 + 8, b1 + 18)});
        g.setShape(GradientDrawable.RECTANGLE);
        g.setCornerRadius(dp(Math.round(radiusDp)));
        g.setStroke(Math.max(1, dp(1)), Color.argb(86, 255, 255, 255));
        return g;
    }

    /** Softer glass for cards sitting inside the drawer: same surface,
        but a barely-there hairline so nested borders don't stack up
        into a harsh bright outline. */
    private GradientDrawable glassSoft(float radiusDp) {
        GradientDrawable g = glass(radiusDp);
        g.setStroke(1, Color.argb(38, 255, 255, 255));
        return g;
    }

    /** Near-opaque glass colour stops for vehicle rows, painted as
        part of the row's single silhouette (see StretchRowLayout). */
    private int[] glassOpaqueColors() {
        if (isSolid() || nightMode) {
            int c = nightMode && !isSolid() ? Color.rgb(24,24,32) : solidCard();
            return new int[]{c, c, c};
        }
        int a = accent();
        int r1 = 34 + Color.red(a) / 6, g1 = 38 + Color.green(a) / 6, b1 = 66 + Color.blue(a) / 5;
        return new int[]{Color.argb(248, r1 + 22, g1 + 22, b1 + 26),
                         Color.argb(244, r1, g1, b1),
                         Color.argb(246, r1 + 10, g1 + 8, b1 + 18)};
    }

    private GradientDrawable glassAccent(float radiusDp) {
        int a = accent();
        if (isSolid()) {
            GradientDrawable g = rounded(a, radiusDp);
            // Silver-white fills (black/gray themes) take a faint dark
            // hairline; saturated fills keep the bright glass edge.
            g.setStroke(Math.max(1, dp(1)), fgOn(a) == Color.WHITE
                    ? Color.argb(70, 255, 255, 255) : Color.argb(28, 0, 0, 0));
            return g;
        }
        int light = Color.rgb(
                Math.min(255, Color.red(a) + 46),
                Math.min(255, Color.green(a) + 46),
                Math.min(255, Color.blue(a) + 46));
        GradientDrawable g = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR, new int[]{light, a});
        g.setShape(GradientDrawable.RECTANGLE);
        g.setCornerRadius(dp(Math.round(radiusDp)));
        g.setStroke(Math.max(1, dp(1)), Color.argb(190, 255, 255, 255));
        return g;
    }

    private RippleDrawable ripple(GradientDrawable bg) {
        return new RippleDrawable(ColorStateList.valueOf(accentAlpha(38)), bg, bg);
    }

    private void cardify(View v, float radiusDp) {
        // No elevation / clipToOutline: on some GPUs the shadow+clip pass
        // painted a mismatched opaque white box inside the card.
        v.setBackground(glass(radiusDp));
        v.setElevation(0);
    }

    /** Subtle iOS-like press feedback: slight scale + fade, never consumes the click. */
    private void pressFeedback(final View v) {
        v.setOnTouchListener((view, ev) -> {
            if (ev.getAction() == MotionEvent.ACTION_DOWN) {
                view.animate().scaleX(0.965f).scaleY(0.965f).alpha(0.9f).setDuration(130).setInterpolator(EASE_OUT).start();
            } else if (ev.getAction() == MotionEvent.ACTION_UP || ev.getAction() == MotionEvent.ACTION_CANCEL) {
                view.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(280).setInterpolator(EASE_OUT).start();
            }
            return false;
        });
    }

    private void pressFeedbackAlpha(final View v) {
        v.setOnTouchListener((view, ev) -> {
            if (ev.getAction() == MotionEvent.ACTION_DOWN) {
                view.animate().alpha(0.88f).setDuration(120).setInterpolator(EASE_OUT).start();
            } else if (ev.getAction() == MotionEvent.ACTION_UP
                    || ev.getAction() == MotionEvent.ACTION_CANCEL) {
                view.animate().alpha(1f).setDuration(260).setInterpolator(EASE_OUT).start();
            }
            return false;
        });
    }

    private TextView text(String s, int sp, boolean bold, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setTypeface(bold ? TYPEFACE_BOLD : Typeface.DEFAULT);
        t.setIncludeFontPadding(false);
        return t;
    }

    /** Money/number label that never truncates: single line, font
     *  shrinks from maxSp down to minSp until the whole number fits
     *  its column (e.g. +¥12,345 / ¥123,456 in a 1/3-width cell).
     *
     *  This deliberately does NOT use Android AutoSize: with
     *  weight-allocated columns AutoSize measured against the wrong
     *  width and left text at full size, so long numbers were
     *  clipped mid-digit (+¥50,17 / ¥831,70). FitTextView measures
     *  the text itself with Paint against the real available width
     *  during onMeasure, so the chosen size always fits. */
    private TextView fitNumber(TextView t, int maxSp, int minSp) {
        FitTextView f = new FitTextView(maxSp, minSp);
        f.setText(t.getText());
        f.setTextColor(t.getCurrentTextColor());
        f.setTypeface(t.getTypeface());
        f.setGravity(t.getGravity());
        f.setLayoutParams(lp(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        return f;
    }


    /** Simplified flat vector magnifying glass (circle + handle),
        drawn programmatically — no emoji, iOS-style stroke. */
    private class SearchIconView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float strokeDp;
        private final float glyphFraction; // glyph extent / view size
        SearchIconView(int color, float strokeDp, float glyphFraction) {
            super(MainActivity.this);
            this.strokeDp = strokeDp;
            this.glyphFraction = glyphFraction;
            paint.setColor(color);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeCap(Paint.Cap.ROUND);
        }
        void setIconColor(int color) { paint.setColor(color); invalidate(); }
        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float w = getWidth(), h = getHeight();
            float size = Math.min(w, h);
            if (size <= 0) return;
            paint.setStrokeWidth(strokeDp * density);
            // iOS proportions: in the 42dp collapsed circle the whole
            // glyph spans ~40% of the diameter (same visual weight as
            // the ≡ beside it), thin ~1.8dp stroke, optically centred
            // by bounding box (handle included).
            float extent = size * glyphFraction;
            float r = extent * 0.36f;
            float len = extent * 0.28f;
            float c45 = 0.7071f;
            float off = (-r + (r + len) * c45) / 2f;
            float cx = w / 2f - off;
            float cy = h / 2f - off;
            canvas.drawCircle(cx, cy, r, paint);
            float x1 = cx + r * c45;
            float y1 = cy + r * c45;
            canvas.drawLine(x1, y1, x1 + len * c45, y1 + len * c45, paint);
        }
    }

    private class FitTextView extends TextView {
        private final float maxSp;
        private final float minSp;
        private final Paint measurePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private boolean applying;

        FitTextView(float maxSp, float minSp) {
            super(MainActivity.this);
            this.maxSp = maxSp;
            this.minSp = minSp;
            setSingleLine(true);
            setMaxLines(1);
            setEllipsize(null);
            setIncludeFontPadding(false);
            setTextSize(maxSp);
        }

        private float spToPx(float sp) {
            return android.util.TypedValue.applyDimension(
                    android.util.TypedValue.COMPLEX_UNIT_SP, sp,
                    getResources().getDisplayMetrics());
        }

        /** Largest size in [minSp, maxSp] whose measured text width
         *  fits availPx (minus a 2dp safety margin for glyph side
         *  bearings), in 0.25sp steps. */
        private float fittedPx(int availPx) {
            CharSequence txt = getText();
            if (txt == null || txt.length() == 0 || availPx <= 0)
                return spToPx(maxSp);
            float avail = availPx - dp(2);
            measurePaint.set(getPaint());
            float lo = minSp, hi = maxSp, best = minSp;
            while (hi - lo > 0.24f) {
                float mid = (lo + hi) / 2f;
                measurePaint.setTextSize(spToPx(mid));
                if (measurePaint.measureText(txt, 0, txt.length()) <= avail) {
                    best = mid;
                    lo = mid;
                } else {
                    hi = mid;
                }
            }
            // Verify the floor really fits; if even minSp overflows
            // (extremely long number), go below it rather than clip.
            measurePaint.setTextSize(spToPx(best));
            if (measurePaint.measureText(txt, 0, txt.length()) > avail
                    && avail > 0) {
                float scale = avail
                        / measurePaint.measureText(txt, 0, txt.length());
                best = Math.max(8f, best * scale * 0.98f);
            }
            return spToPx(best);
        }

        private boolean applyFit(int availPx) {
            if (applying || availPx <= 0) return false;
            float px = fittedPx(availPx);
            if (Math.abs(px - getTextSize()) < 0.5f) return false;
            applying = true;
            setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, px);
            applying = false;
            return true;
        }

        @Override
        protected void onMeasure(int widthSpec, int heightSpec) {
            int mode = MeasureSpec.getMode(widthSpec);
            int size = MeasureSpec.getSize(widthSpec);
            if (mode != MeasureSpec.UNSPECIFIED && size > 0) {
                applyFit(size - getPaddingLeft() - getPaddingRight());
            }
            super.onMeasure(widthSpec, heightSpec);
        }

        @Override
        protected void onLayout(boolean changed, int l, int t, int r, int b) {
            super.onLayout(changed, l, t, r, b);
            // Safety net: if the laid-out width ended up narrower
            // than the measure spec promised, shrink to the real
            // width and re-measure height once.
            if (applyFit(getWidth() - getPaddingLeft() - getPaddingRight())) {
                post(this::requestLayout);
            }
        }

        @Override
        protected void onTextChanged(CharSequence text, int start,
                                     int lengthBefore, int lengthAfter) {
            super.onTextChanged(text, start, lengthBefore, lengthAfter);
            // setText already requests layout; onMeasure refits.
            // If we already have a width, fit immediately too so a
            // same-frame draw never shows the old size clipped.
            if (getWidth() > 0) {
                applyFit(getWidth() - getPaddingLeft() - getPaddingRight());
            }
        }
    }

    private LinearLayout.LayoutParams lp(int w, int h) { return new LinearLayout.LayoutParams(w, h); }
    private LinearLayout.LayoutParams lpMargins(int w, int h, int l, int t, int r, int b) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h);
        p.setMargins(dp(l), dp(t), dp(r), dp(b));
        return p;
    }

    private View spacer(int hDp) {
        View v = new View(this);
        v.setLayoutParams(lp(ViewGroup.LayoutParams.MATCH_PARENT, dp(hDp)));
        return v;
    }

    private View hairline() {
        View v = new View(this);
        v.setBackgroundColor(hairlineColor());
        v.setLayoutParams(lp(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(1) / 2)));
        return v;
    }

    private Button pillButton(String s, int bgColor, int fgColor, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextSize(16);
        b.setTextColor(fgColor);
        b.setTypeface(TYPEFACE_BOLD);
        b.setBackground(ripple(rounded(bgColor, 999)));
        b.setStateListAnimator(null);
        b.setMinHeight(dp(52));
        b.setPadding(dp(18), 0, dp(18), 0);
        b.setOnClickListener(l);
        pressFeedback(b);
        return b;
    }

    private EditText input(String hint, String value, boolean number, boolean password) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setText(value == null ? "" : value);
        e.setSingleLine(true);
        e.setTextSize(16);
        e.setTextColor(label());
        e.setHintTextColor(tertiary());
        GradientDrawable inBg = rounded(isLight() ? Color.rgb(242,242,247) : Color.argb(92, 255, 255, 255), 14); inBg.setStroke(Math.max(1, dp(1)/2), isLight() ? Color.rgb(216,216,222) : Color.argb(64, 255, 255, 255)); e.setBackground(inBg);
        e.setPadding(dp(14), 0, dp(14), 0);
        e.setMinHeight(dp(52));
        int type = InputType.TYPE_CLASS_TEXT;
        if (number) type = InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL | InputType.TYPE_NUMBER_FLAG_SIGNED;
        if (password) type = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD;
        e.setInputType(type);
        return e;
    }

    private TextView fieldLabel(String s) {
        TextView t = text(s, 13, true, secondary());
        t.setPadding(dp(4), dp(14), dp(4), dp(6));
        return t;
    }

    /** Soft color-wash background with blurred-looking radial glows.
        Shaders are built once per size and the view lives on its own
        hardware layer, so scrolling translucent cards over it does not
        re-rasterise huge radial gradients every frame. Five glows
        (previously eight stacked pairs plus centre) with alpha boosted to match. */
    private class GlassBackground extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private Shader baseShader;
        private final Shader[] glowShaders = new Shader[5];
        private final float[] glowX = new float[5];
        private final float[] glowY = new float[5];
        private final float[] glowR = new float[5];

        GlassBackground() {
            super(MainActivity.this);
            setLayerType(View.LAYER_TYPE_HARDWARE, null);
        }

        private int boosted(int color) {
            int a = Math.min(255, Math.round(Color.alpha(color) * (nightMode ? 0.35f : 1.45f)));
            return Color.argb(a, Color.red(color), Color.green(color), Color.blue(color));
        }

        @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
            super.onSizeChanged(w, h, ow, oh);
            if (w <= 0 || h <= 0) return;
            baseShader = new LinearGradient(0, 0, w, h,
                    bgGradient(), null, Shader.TileMode.CLAMP);
            float[][] spots = {
                    {0.88f, 0.04f, 0.72f}, {0.02f, 0.34f, 0.62f},
                    {0.95f, 0.72f, 0.68f}, {0.15f, 1.02f, 0.75f},
                    {0.55f, 0.50f, 0.60f}};
            for (int i = 0; i < 5; i++) {
                glowX[i] = w * spots[i][0];
                glowY[i] = h * spots[i][1];
                glowR[i] = w * spots[i][2];
                glowShaders[i] = new RadialGradient(glowX[i], glowY[i], glowR[i],
                        i < 4 ? boosted(THEME_GLOWS[themeIndex][i]) : THEME_GLOWS[themeIndex][0], Color.TRANSPARENT,
                        Shader.TileMode.CLAMP);
            }
        }

        @Override protected void onDraw(Canvas c) {
            int w = getWidth(), h = getHeight();
            if (baseShader == null) return;
            paint.setShader(baseShader);
            c.drawRect(0, 0, w, h, paint);
            if (isSolid()) { paint.setShader(null); return; }
            for (int i = 0; i < 5; i++) {
                paint.setShader(glowShaders[i]);
                c.drawCircle(glowX[i], glowY[i], glowR[i], paint);
            }
            paint.setShader(null);
        }
    }

    /** Main-content frame while the drawer opens: the whole interface
        (scroll content, floating header, dock, scrim) is clipped to a
        rounded-rect silhouette whose radius grows with drawer progress
        (0 closed -> 38dp fully open, matching the drawer's 32dp right
        corners), finished with a faint hairline just inside the edge.
        No bright outline: the hairline is low-alpha white tinted toward
        the theme accent and fades in with progress. Closed (radius 0)
        dispatchDraw is a plain pass-through, so normal scrolling pays
        no clipping cost; path/rect/paints are cached and only rebuilt
        when progress or size changes. */
    private class MainFrameLayout extends FrameLayout {
        private final Path clipPath = new Path();
        private final RectF frameRect = new RectF();
        private final RectF hairlineRect = new RectF();
        private final Paint hairlinePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private float frameProgress = 0f;
        private float radiusPx = 0f;

        MainFrameLayout() {
            super(MainActivity.this);
            hairlinePaint.setStyle(Paint.Style.STROKE);
            hairlinePaint.setStrokeWidth(Math.max(1f, density * 0.75f));
        }

        void setFrameProgress(float progress) {
            progress = Math.max(0f, Math.min(1f, progress));
            if (Math.abs(progress - frameProgress) < 0.001f) return;
            frameProgress = progress;
            radiusPx = dp(38) * progress;
            rebuildPath();
            invalidate();
        }

        private void rebuildPath() {
            frameRect.set(0, 0, getWidth(), getHeight());
            clipPath.reset();
            if (radiusPx > 0.5f && getWidth() > 0 && getHeight() > 0)
                clipPath.addRoundRect(frameRect, radiusPx, radiusPx, Path.Direction.CW);
        }

        @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
            super.onSizeChanged(w, h, ow, oh);
            rebuildPath();
        }

        @Override protected void dispatchDraw(Canvas canvas) {
            if (radiusPx <= 0.5f) {
                super.dispatchDraw(canvas);
                return;
            }
            int save = canvas.save();
            canvas.clipPath(clipPath);
            super.dispatchDraw(canvas);
            canvas.restoreToCount(save);
            // Hairline just inside the silhouette (inset by half the
            // stroke so it never straddles/clips at the edge), alpha
            // proportional to progress so it never pops or glares.
            float inset = hairlinePaint.getStrokeWidth() / 2f;
            hairlineRect.set(frameRect);
            hairlineRect.inset(inset, inset);
            RectF r = hairlineRect;
            if (isLight()) {
                // Light theme: a soft gray definition line, never a
                // white glare line on white cards.
                hairlinePaint.setColor(Color.argb(
                        Math.round(46f * frameProgress), 60, 64, 78));
            } else {
                int a = accent();
                hairlinePaint.setColor(Color.argb(
                        Math.round(44f * frameProgress),
                        (255 * 3 + Color.red(a)) / 4,
                        (255 * 3 + Color.green(a)) / 4,
                        (255 * 3 + Color.blue(a)) / 4));
            }
            canvas.drawRoundRect(r, Math.max(0f, radiusPx - inset),
                    Math.max(0f, radiusPx - inset), hairlinePaint);
        }
    }

    /** Soft shadow cast by the rounded main frame while the drawer is
        open. Sits behind mainWrap and receives the exact same
        translation/scale, drawing layered low-alpha strokes just
        outside the frame silhouette (no blur filter, so it stays on
        the GPU). Invisible and cost-free when the drawer is closed. */
    private class FrameShadowView extends View {
        private final Paint shadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF shadowRect = new RectF();
        private float frameProgress = 0f;

        FrameShadowView() {
            super(MainActivity.this);
            shadowPaint.setStyle(Paint.Style.STROKE);
            setVisibility(View.GONE);
        }

        void setFrameProgress(float progress) {
            progress = Math.max(0f, Math.min(1f, progress));
            if (Math.abs(progress - frameProgress) < 0.001f) return;
            frameProgress = progress;
            setVisibility(progress > 0f ? View.VISIBLE : View.GONE);
            if (progress > 0f) invalidate();
        }

        @Override protected void onDraw(Canvas canvas) {
            if (frameProgress <= 0f) return;
            float radius = dp(38) * frameProgress;
            float step = Math.max(1.5f, density * 2f);
            // 10 expanding rings with quadratic falloff, nudged left
            // and down so the shadow reads as cast onto the drawer
            // side — one clean soft edge, no banding. Lighter on the
            // white theme so the peek stays bright, not gray-washed.
            float peak = isLight() ? 15f : 24f;
            for (int i = 10; i >= 1; i--) {
                float expand = i * step;
                float fall = 1f - i / 11f;
                shadowRect.set(-expand - density * 2f, -expand + density,
                        getWidth() + expand, getHeight() + expand);
                RectF r = shadowRect;
                shadowPaint.setStrokeWidth(step * 1.2f);
                shadowPaint.setColor(Color.argb(
                        Math.round(peak * fall * fall * frameProgress),
                        8, 10, 24));
                canvas.drawRoundRect(r, radius + expand, radius + expand, shadowPaint);
            }
        }
    }

    /** Sub-page surface for iOS-style push/pop transitions: an opaque
        theme-gradient sheet that slides in from the right over home.
        Its left corners are rounded (30dp) while it is in motion or
        being edge-dragged, settling square when fully entered, with a
        faint hairline on the leading edge. Cached path/paints/shader;
        clipping only while the radius is non-zero. */
    private class PageFrameLayout extends FrameLayout {
        private final Path clipPath = new Path();
        private final RectF rect = new RectF();
        private final float[] radii = new float[8];
        private final Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint hairlinePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private Shader bgShader;
        private float radiusPx = 0f;
        private float progress = 0f;

        PageFrameLayout() {
            super(MainActivity.this);
            hairlinePaint.setStyle(Paint.Style.STROKE);
            hairlinePaint.setStrokeWidth(Math.max(1f, density * 0.75f));
        }

        void setPageProgress(float p) {
            progress = Math.max(0f, Math.min(1f, p));
            // Full 30dp through most of the travel, easing square only
            // in the last quarter as the page settles full-screen.
            radiusPx = dp(30) * Math.min(1f, (1f - progress) * 4f);
            rebuildPath();
            invalidate();
        }

        private void rebuildPath() {
            rect.set(0, 0, getWidth(), getHeight());
            clipPath.reset();
            if (radiusPx > 0.5f && getWidth() > 0 && getHeight() > 0) {
                radii[0] = radii[1] = radiusPx;   // top-left
                radii[2] = radii[3] = 0f;         // top-right (off-screen)
                radii[4] = radii[5] = 0f;         // bottom-right
                radii[6] = radii[7] = radiusPx;   // bottom-left
                clipPath.addRoundRect(rect, radii, Path.Direction.CW);
            }
        }

        @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
            super.onSizeChanged(w, h, ow, oh);
            if (w > 0 && h > 0)
                bgShader = new LinearGradient(0, 0, w, h,
                        bgGradient(), null, Shader.TileMode.CLAMP);
            rebuildPath();
        }

        @Override protected void dispatchDraw(Canvas canvas) {
            boolean clip = radiusPx > 0.5f;
            int save = canvas.save();
            if (clip) canvas.clipPath(clipPath);
            bgPaint.setShader(bgShader);
            canvas.drawRect(0, 0, getWidth(), getHeight(), bgPaint);
            bgPaint.setShader(null);
            super.dispatchDraw(canvas);
            canvas.restoreToCount(save);
            if (clip) {
                int a = accent();
                hairlinePaint.setColor(Color.argb(
                        Math.round(66f * Math.min(1f, (1f - progress) * 3f)),
                        (255 * 3 + Color.red(a)) / 4,
                        (255 * 3 + Color.green(a)) / 4,
                        (255 * 3 + Color.blue(a)) / 4));
                canvas.drawPath(clipPath, hairlinePaint);
            }
        }
    }

    // ---------- UI ----------
    private void buildUi() {
        searchCompact = false;
        searchProgress = 0f;
        searchAnimGen++;
        scrollMorphAccum = 0;
        if (searchAnimator != null) searchAnimator.cancel();
        searchAnimator = null;
        if (drawerAnimator != null) drawerAnimator.cancel();
        drawerAnimator = null;
        if (pageAnimator != null) pageAnimator.cancel();
        pageAnimator = null;
        pageDragging = false;
        pageDragCandidate = false;
        pageExiting = false;
        // Rebuild (theme change) restores the current page settled.
        pageProgress = currentPage != 0 ? 1f : 0f;
        sidebarWidthPx = sidebarWidthForWindow();
        tabletMode = sidebarWidthPx > 0;
        // Right-pane width (dock sizing on tablets); sub-pages slide
        // across the FULL window width on every form factor.
        screenWidthPx = getResources().getDisplayMetrics().widthPixels
                - sidebarWidthPx;
        pageWidthPx = getResources().getDisplayMetrics().widthPixels;
        lastRefreshSignature = null;
        lastSearchCircleStyleKey = null;
        if (searchRefreshRunnable != null) main.removeCallbacks(searchRefreshRunnable);
        searchRefreshRunnable = null;
        if (searchScrollRunnable != null) main.removeCallbacks(searchScrollRunnable);
        searchScrollRunnable = null;
        lastFilterIndex = -1;
        Window window = getWindow();
        window.setStatusBarColor(Color.TRANSPARENT);
        window.setNavigationBarColor(Color.TRANSPARENT);
        // Window backdrop matches the drawer panel, never the white
        // splash windowBackground from styles.xml: when the drawer
        // (or a sub-page push) scales the main frame down, the strip
        // revealed at the bottom/top is this color, so no white edge
        // shows in dark themes.
        window.setBackgroundDrawable(new ColorDrawable(drawerPanelColor()));
        window.getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                | (isLight() && splashOverlay == null
                        ? View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
                                | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR : 0));

        FrameLayout frame = new FrameLayout(this);
        rootFrame = frame;
        frame.setBackgroundColor(drawerPanelColor());
        frame.addView(new GlassBackground(),
                new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        ScrollView scroll = new ScrollView(this);
        homeScroll = scroll;
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        final int topThreshold = dp(24), closeDelta = dp(2);
        // Hysteresis: a morph only triggers after ~18dp of accumulated
        // travel in ONE direction. The old per-event dy>3dp test flipped
        // sign constantly during flings, edge bounce and finger jitter,
        // retriggering (and cancelling) the morph many times a second —
        // the visible "stuck" search bar. Direction changes reset the
        // accumulator, so a deliberate reversal still responds within a
        // few scroll events, but jitter never thrashes the animation.
        final int morphTravel = dp(18);
        scroll.setOnScrollChangeListener((v, x, y, ox, oy) -> {
            int dy = y - oy;
            if (Math.abs(dy) > closeDelta && openSwipeRow != null) closeSwipeRow(true);
            if (y <= topThreshold) {
                scrollMorphAccum = 0;
                setDockCompact(false, true); setSearchCompact(false, true);
            } else if (dy != 0) {
                if ((dy > 0) != (scrollMorphAccum > 0)) scrollMorphAccum = 0;
                scrollMorphAccum += dy;
                if (scrollMorphAccum >= morphTravel) {
                    scrollMorphAccum = 0;
                    setDockCompact(true, true); setSearchCompact(true, true);
                } else if (scrollMorphAccum <= -morphTravel) {
                    scrollMorphAccum = 0;
                    setDockCompact(false, true); setSearchCompact(false, true);
                }
            }
            lastScrollY = y;
        });
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(tabletMode ? 24 : 20), dp(112), dp(tabletMode ? 24 : 20), dp(144));
        scroll.addView(root);
        // Tablet: summary (title/total/balances/stats/差额) lives in
        // its own scrollable left column; root becomes the right pane
        // holding only 车辆记录. Phone: summaryRoot IS root (unchanged).
        LinearLayout summaryRoot = root;
        summaryScroll = null;
        FrameLayout leftPane = null;
        if (tabletMode) {
            summaryRoot = new LinearLayout(this);
            summaryRoot.setOrientation(LinearLayout.VERTICAL);
            summaryRoot.setPadding(dp(24), dp(112), dp(24), dp(40));
            summaryScroll = new ScrollView(this);
            summaryScroll.setFillViewport(true);
            summaryScroll.setVerticalScrollBarEnabled(false);
            summaryScroll.addView(summaryRoot);
            leftPane = new FrameLayout(this);
            // Panel surface for the left column + hairline divider,
            // so the two columns read as one intentional layout.
            GradientDrawable leftBg = new GradientDrawable(
                    GradientDrawable.Orientation.TL_BR,
                    new int[]{drawerPanelColor(), drawerPanelColor()});
            leftBg.setShape(GradientDrawable.RECTANGLE);
            leftPane.setBackground(leftBg);
            leftPane.addView(summaryScroll, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT));
            View divider = new View(this);
            divider.setBackgroundColor(isLight()
                    ? Color.argb(38, 60, 64, 78)
                    : Color.argb(40, 255, 255, 255));
            FrameLayout.LayoutParams divLp = new FrameLayout.LayoutParams(
                    Math.max(1, dp(1)), ViewGroup.LayoutParams.MATCH_PARENT);
            divLp.gravity = Gravity.END;
            leftPane.addView(divider, divLp);
        }
        // Backdrop behind the scaled main frame: fades in with drawer
        // progress in the drawer's own panel color, so the area
        // revealed around the shrunken, rounded main UI (top/bottom
        // corners) reads as one intentional surface with the drawer
        // instead of a mismatched strip of home background.
        drawerBackdrop = new View(this);
        drawerBackdrop.setBackground(drawerPanelDrawable());
        float backdropP = Math.max(drawerProgress, pageProgress);
        drawerBackdrop.setAlpha(backdropP);
        drawerBackdrop.setVisibility(backdropP > 0f ? View.VISIBLE : View.GONE);
        frame.addView(drawerBackdrop, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        // Soft shadow behind the rounded main frame (drawer-open only),
        // transformed in lockstep with mainWrap in applyDrawerProgress.
        mainFrameShadow = new FrameShadowView();
        mainFrameShadow.setPivotX(0f);
        frame.addView(mainFrameShadow, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        mainWrap = new MainFrameLayout();
        // Scale around the left edge while the drawer opens, so the main
        // UI stays flush with the drawer's right edge instead of leaving
        // a bright strip of background showing between the two.
        mainWrap.setPivotX(0f);
        // homePane receives the floating header/dock/fab: the right
        // pane on tablets, mainWrap itself on phones.
        FrameLayout homePane = mainWrap;
        if (tabletMode) {
            LinearLayout split = new LinearLayout(this);
            split.setOrientation(LinearLayout.HORIZONTAL);
            split.addView(leftPane, lp(sidebarWidthPx,
                    ViewGroup.LayoutParams.MATCH_PARENT));
            FrameLayout rightPane = new FrameLayout(this);
            LinearLayout.LayoutParams rightLp = lp(0,
                    ViewGroup.LayoutParams.MATCH_PARENT);
            rightLp.weight = 1f;
            split.addView(rightPane, rightLp);
            mainWrap.addView(split, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT));
            homePane = rightPane;
        }
        homePane.addView(scroll, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        frame.addView(mainWrap, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        mainWrap.setFrameProgress(drawerProgress);
        mainFrameShadow.setFrameProgress(drawerProgress);

        // Header (eyebrow / large title) scrolls under the floating top row
        TextView eyebrow = text("车辆买卖", 13, true, accent());
        eyebrow.setLetterSpacing(0.12f);
        summaryRoot.addView(eyebrow);
        summaryRoot.addView(spacer(4));
        homeTitle = text(currentLedgerName(), 36, true, label());
        summaryRoot.addView(homeTitle);
        summaryRoot.addView(spacer(6));
        summaryRoot.addView(text("余额、车辆与利润，一眼看清", 15, false, secondary()));
        summaryRoot.addView(spacer(20));

        // Floating top row: ≡ circle + search pill on the SAME row.
        // Scrolling up morphs the search pill into a search-icon circle (same
        // interaction as dock -> + circle); scrolling down expands it.
        headerBar = new FrameLayout(this);
        TextView burger = text("≡", 20, true, label());
        burger.setGravity(Gravity.CENTER);
        burger.setBackground(ripple(glass(14)));
        burger.setContentDescription("打开侧边栏");
        burger.setClickable(true);
        burger.setOnClickListener(v -> openDrawer(true));
        pressFeedback(burger);
        if (tabletMode && leftPane != null) {
            // ≡ sits at the top of the left summary column; the menu
            // itself is the right-swipe drawer overlay again.
            FrameLayout.LayoutParams burgerLp = new FrameLayout.LayoutParams(dp(42), dp(42));
            burgerLp.gravity = Gravity.START | Gravity.TOP;
            burgerLp.setMargins(dp(24), dp(52), 0, 0);
            leftPane.addView(burger, burgerLp);
        } else {
            FrameLayout.LayoutParams burgerLp = new FrameLayout.LayoutParams(dp(42), dp(42));
            burgerLp.gravity = Gravity.START | Gravity.CENTER_VERTICAL;
            headerBar.addView(burger, burgerLp);
        }

        searchBar = new FrameLayout(this);
        searchBar.setBackground(glass(999));
        searchExpanded = new LinearLayout(this);
        searchExpanded.setOrientation(LinearLayout.HORIZONTAL);
        searchExpanded.setGravity(Gravity.CENTER_VERTICAL);
        searchExpanded.setPadding(dp(15), 0, dp(6), 0);
        SearchIconView searchIcon = new SearchIconView(secondary(), 1.7f, 0.80f);
        searchIcon.setContentDescription("搜索");
        searchExpanded.addView(searchIcon, lpMargins(dp(19),
                dp(19), 0, 0, 7, 0));
        searchInput = new EditText(this);
        searchInput.setHint("搜索车辆");
        searchInput.setText(searchQuery);
        searchInput.setSingleLine(true);
        searchInput.setTextSize(15);
        searchInput.setTextColor(label());
        searchInput.setHintTextColor(tertiary());
        searchInput.setBackgroundColor(Color.TRANSPARENT);
        searchInput.setPadding(0, 0, 0, 0);
        searchInput.setInputType(InputType.TYPE_CLASS_TEXT);
        searchInput.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        searchInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence cs, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence cs, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable e) {
                String q = e.toString().trim();
                if (!q.equals(searchQuery)) {
                    searchQuery = q;
                    // Live-filter while typing, but debounced: rebuilding
                    // 44 cards on every keystroke (incl. IME composition)
                    // was a major source of typing lag. Coalesce bursts
                    // into one rebuild ~140ms after the last keystroke.
                    // Scroll-to-match still happens on Enter (submitSearch).
                    if (searchRefreshRunnable != null)
                        main.removeCallbacks(searchRefreshRunnable);
                    searchRefreshRunnable = () -> refresh();
                    main.postDelayed(searchRefreshRunnable, 140);
                }
                if (searchClear != null)
                    searchClear.setVisibility(q.isEmpty() ? View.GONE : View.VISIBLE);
                updateSearchCircleStyle();
            }
        });
        // Pressing Enter / the keyboard's search key slides to the
        // first matching vehicle (see submitSearch).
        searchInput.setOnEditorActionListener((v, actionId, event) -> {
            boolean enterKey = event != null
                    && event.getAction() == KeyEvent.ACTION_DOWN
                    && (event.getKeyCode() == KeyEvent.KEYCODE_ENTER
                        || event.getKeyCode() == KeyEvent.KEYCODE_NUMPAD_ENTER);
            if (actionId == EditorInfo.IME_ACTION_SEARCH
                    || actionId == EditorInfo.IME_ACTION_DONE || enterKey) {
                submitSearch();
                return true;
            }
            return false;
        });
        searchInput.setOnKeyListener((v, keyCode, event) -> {
            if (event.getAction() == KeyEvent.ACTION_DOWN
                    && (keyCode == KeyEvent.KEYCODE_ENTER
                        || keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER)) {
                submitSearch();
                return true;
            }
            return false;
        });
        searchInput.setOnFocusChangeListener((v, hasFocus) -> {
            if (!hasFocus && homeScroll != null && homeScroll.getScrollY() > dp(24))
                setSearchCompact(true, true);
        });
        LinearLayout.LayoutParams searchLp = lp(0, dp(42));
        searchLp.weight = 1f;
        searchExpanded.addView(searchInput, searchLp);
        searchClear = text("✕", 14, true, secondary());
        searchClear.setGravity(Gravity.CENTER);
        searchClear.setBackground(ripple(rounded(Color.argb(48, 255, 255, 255), 999)));
        searchClear.setContentDescription("清除搜索");
        searchClear.setClickable(true);
        searchClear.setVisibility(searchQuery.isEmpty() ? View.GONE : View.VISIBLE);
        searchClear.setOnClickListener(v -> { if (searchInput != null) searchInput.setText(""); });
        pressFeedback(searchClear);
        searchExpanded.addView(searchClear, lp(dp(32), dp(32)));
        searchBar.addView(searchExpanded, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        searchCircle = new SearchIconView(label(), 1.8f, 0.42f);
        searchCircle.setContentDescription("搜索车辆");
        searchCircle.setClickable(true);
        searchCircle.setVisibility(View.GONE);
        searchCircle.setAlpha(0f);
        searchCircle.setOnClickListener(v -> {
            setSearchCompact(false, true);
            if (searchInput != null) {
                searchInput.requestFocus();
                searchInput.setSelection(searchInput.getText().length());
                android.view.inputmethod.InputMethodManager imm =
                        (android.view.inputmethod.InputMethodManager)
                                getSystemService(INPUT_METHOD_SERVICE);
                if (imm != null) searchInput.postDelayed(() -> imm.showSoftInput(searchInput,
                        android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT), 140);
            }
        });
        pressFeedback(searchCircle);
        searchBar.addView(searchCircle, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        FrameLayout.LayoutParams searchBarLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(42));
        searchBarLp.gravity = Gravity.END | Gravity.CENTER_VERTICAL;
        searchBarLp.setMargins(dp(tabletMode ? 0 : 52), 0, 0, 0);
        headerBar.addView(searchBar, searchBarLp);
        updateSearchCircleStyle();

        // Frosted backdrop behind floating header: content scrolling under
        // it is dimmed by a theme-tinted gradient instead of clashing
        // through the translucent search pill (iOS-style scroll edge).
        View headerScrim = new View(this);
        int scrimBase = THEME_GRADIENT[themeIndex][0];
        GradientDrawable scrimBg = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{Color.argb(242, Color.red(scrimBase), Color.green(scrimBase), Color.blue(scrimBase)),
                          Color.argb(205, Color.red(scrimBase), Color.green(scrimBase), Color.blue(scrimBase)),
                          Color.argb(90, Color.red(scrimBase), Color.green(scrimBase), Color.blue(scrimBase)),
                          Color.TRANSPARENT});
        scrimBg.setShape(GradientDrawable.RECTANGLE);
        headerScrim.setBackground(scrimBg);
        FrameLayout.LayoutParams scrimLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(118));
        scrimLp.gravity = Gravity.TOP;
        homePane.addView(headerScrim, scrimLp);

        FrameLayout.LayoutParams headerLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(42));
        headerLp.gravity = Gravity.TOP;
        headerLp.setMargins(dp(tabletMode ? 24 : 20), dp(52), dp(tabletMode ? 24 : 20), 0);
        homePane.addView(headerBar, headerLp);

        // Hero balance card
        LinearLayout hero = new LinearLayout(this);
        hero.setOrientation(LinearLayout.VERTICAL);
        hero.setPadding(dp(22), dp(20), dp(22), dp(10));
        cardify(hero, 28);
        // 总计 label + a small pill naming only the magnitude of the
        // highest place, e.g. ¥10,000 -> 万, ¥1,234,567 -> 百万.
        LinearLayout totalLabelRow = new LinearLayout(this);
        totalLabelRow.setOrientation(LinearLayout.HORIZONTAL);
        totalLabelRow.setGravity(Gravity.CENTER_VERTICAL);
        totalLabelRow.addView(text("总计", 13, true, secondary()));
        grandTotalUnitView = text("个", 11, true, accent());
        grandTotalUnitView.setBackground(rounded(accentAlpha(28), 999));
        grandTotalUnitView.setPadding(dp(8), dp(2), dp(8), dp(2));
        LinearLayout.LayoutParams unitLp = lp(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        unitLp.setMargins(dp(8), 0, 0, 0);
        totalLabelRow.addView(grandTotalUnitView, unitLp);
        hero.addView(totalLabelRow);
        hero.addView(spacer(4));
        grandTotalView = fitNumber(text("¥0", 38, true, label()), 38, 20);
        hero.addView(grandTotalView);
        hero.addView(spacer(6));
        // Composition line: balance total + unsold vehicle amount = grand total.
        // Sold vehicles are not added again (proceeds already in balances).
        breakdownView = fitNumber(text("总余额 ¥0 ＋ 车辆金额（在售＋应收） ¥0", 13, false, secondary()), 13, 10);
        hero.addView(breakdownView);
        hero.addView(spacer(16));
        hero.addView(hairline());

        LinearLayout balRow = new LinearLayout(this);
        balRow.setOrientation(LinearLayout.HORIZONTAL);
        balanceWechat = balanceCell(balRow, "微信", GREEN, "wechat");
        balRow.addView(vDivider());
        balanceAlipay = balanceCell(balRow, "支付宝", BLUE, "alipay");
        balRow.addView(vDivider());
        balanceBank = balanceCell(balRow, "银行卡", PURPLE, "bank");
        hero.addView(balRow);
        hero.addView(hairline());
        // 总余额 pool under the three accounts: every record deducts/
        // adds here (the user may not know which account paid).
        LinearLayout totalBalRow = new LinearLayout(this);
        totalBalRow.setOrientation(LinearLayout.HORIZONTAL);
        totalBalRow.setGravity(Gravity.CENTER_VERTICAL);
        totalBalRow.setMinimumHeight(dp(56));
        totalBalRow.setPadding(dp(4), dp(8), dp(4), dp(8));
        totalBalRow.setBackground(ripple(rounded(Color.TRANSPARENT, 18)));
        totalBalRow.setClickable(true);
        totalBalRow.setContentDescription("总余额，点按修改");
        totalBalRow.setOnClickListener(v -> editTotalBalance());
        pressFeedback(totalBalRow);
        LinearLayout totalBalTexts = new LinearLayout(this);
        totalBalTexts.setOrientation(LinearLayout.VERTICAL);
        totalBalTexts.addView(text("总余额", 15, true, label()));
        totalBalTexts.addView(text("记账自动从这里扣 / 加 · 点按可改", 12, false, secondary()));
        totalBalRow.addView(totalBalTexts, lp(0, ViewGroup.LayoutParams.WRAP_CONTENT));
        ((LinearLayout.LayoutParams) totalBalTexts.getLayoutParams()).weight = 1f;
        totalBalanceView = fitNumber(text("¥0", 19, true, label()), 19, 12);
        totalBalanceView.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        // fitNumber defaults to MATCH_PARENT width, which in this
        // horizontal row squeezed the label column to zero and
        // stretched the card; wrap content instead.
        totalBalRow.addView(totalBalanceView, lp(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        TextView totalBalChev = text("›", 22, false, tertiary());
        totalBalChev.setGravity(Gravity.CENTER);
        totalBalRow.addView(totalBalChev, lpMargins(dp(28), dp(40), 4, 0, 0, 0));
        hero.addView(totalBalRow);
        summaryRoot.addView(hero);
        summaryRoot.addView(spacer(14));

        // Stats row
        LinearLayout stats = new LinearLayout(this);
        stats.setOrientation(LinearLayout.HORIZONTAL);
        profitView = statCard(stats, "累计利润", 0);
        occupiedView = statCard(stats, "车辆金额", 1);
        soldView = statCard(stats, "已售车辆", 2);
        summaryRoot.addView(stats);
        summaryRoot.addView(spacer(14));

        // Living expenses by reconciliation: no detailed recording.
        // Total only moves with realized profit and living/other
        // spending, so the unexplained gap at reconcile time is the
        // period's living expense (negative gap = other income).
        LinearLayout livingCard = new LinearLayout(this);
        livingCard.setOrientation(LinearLayout.VERTICAL);
        livingCard.setPadding(dp(20), dp(18), dp(20), dp(16));
        cardify(livingCard, 28);
        LinearLayout livingHead = new LinearLayout(this);
        livingHead.setOrientation(LinearLayout.HORIZONTAL);
        livingHead.setGravity(Gravity.CENTER_VERTICAL);
        TextView livingTitle = text("收益与差额", 16, true, label());
        livingHead.addView(livingTitle, lp(0, ViewGroup.LayoutParams.WRAP_CONTENT));
        ((LinearLayout.LayoutParams) livingTitle.getLayoutParams()).weight = 1f;
        TextView historyBtn = text("记录 ›", 13, true, accent());
        historyBtn.setPadding(dp(10), dp(6), dp(10), dp(6));
        historyBtn.setBackground(ripple(rounded(accentAlpha(28), 999)));
        historyBtn.setClickable(true);
        historyBtn.setContentDescription("查看对账差额记录");
        historyBtn.setOnClickListener(v -> showLivingHistoryDialog());
        pressFeedback(historyBtn);
        livingHead.addView(historyBtn);
        livingCard.addView(livingHead);
        livingCard.addView(spacer(14));
        LinearLayout livingStats = new LinearLayout(this);
        livingStats.setOrientation(LinearLayout.HORIZONTAL);
        theoryProfitView = livingStatCell(livingStats, "理论收益", 0);
        actualProfitView = livingStatCell(livingStats, "实际收益 ✎", 1);
        // 实际收益 is manually fillable for hand checking: tapping the
        // cell opens a sheet where 差额 = 理论收益 − 实际收益 is
        // previewed live as the amount is typed.
        View actualCell = (View) actualProfitView.getParent();
        actualCell.setClickable(true);
        actualCell.setFocusable(true);
        actualCell.setContentDescription("实际收益，点按手动填写");
        // No filled box: identical to 理论收益/差额 columns at rest.
        // Editable affordance is just the accent ✎ in the label plus
        // ripple/press feedback while touching.
        actualCell.setBackground(ripple(rounded(Color.TRANSPARENT, 14)));
        actualCell.setOnClickListener(v -> showManualActualDialog());
        pressFeedback(actualCell);
        diffView = livingStatCell(livingStats, "差额", 2);
        livingCard.addView(livingStats);
        livingCard.addView(spacer(12));
        livingHintView = text("", 13, false, secondary());
        livingHintView.setLineSpacing(dp(3), 1f);
        livingCard.addView(livingHintView);
        livingCard.addView(spacer(14));
        Button reconcileBtn = pillButton("对账", accent(), onAccent(),
                v -> showReconcileDialog());
        reconcileBtn.setBackground(ripple(glassAccent(999)));
        livingCard.addView(reconcileBtn,
                lp(ViewGroup.LayoutParams.MATCH_PARENT, dp(50)));
        summaryRoot.addView(livingCard);
        if (!tabletMode) root.addView(spacer(28));

        // Vehicles section
        LinearLayout sectionRow = new LinearLayout(this);
        sectionRow.setOrientation(LinearLayout.HORIZONTAL);
        sectionRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView sectionTitle = text("车辆记录", 22, true, label());
        sectionRow.addView(sectionTitle, lp(0, ViewGroup.LayoutParams.WRAP_CONTENT));
        ((LinearLayout.LayoutParams) sectionTitle.getLayoutParams()).weight = 1f;
        countPill = text("", 13, true, accent());
        countPill.setBackground(rounded(accentAlpha(28), 999));
        countPill.setPadding(dp(10), dp(4), dp(10), dp(4));
        sectionRow.addView(countPill);
        root.addView(sectionRow);
        root.addView(spacer(4));
        root.addView(text("点按车辆可修改，短左滑删除，左右滑切换分类", 13, false, secondary()));
        root.addView(spacer(14));

        // iOS segmented pill filter with a thumb that SLIDES between segments
        segContainer = new FrameLayout(this);
        segContainer.setBackground(glass(999));
        segThumb = new View(this);
        segThumb.setBackground(glassAccent(999));
        FrameLayout.LayoutParams thumbLp = new FrameLayout.LayoutParams(dp(80), dp(40));
        thumbLp.gravity = Gravity.START | Gravity.CENTER_VERTICAL;
        thumbLp.setMargins(dp(4), dp(4), 0, dp(4));
        segContainer.addView(segThumb, thumbLp);
        LinearLayout seg = new LinearLayout(this);
        seg.setOrientation(LinearLayout.HORIZONTAL);
        seg.setPadding(dp(4), dp(4), dp(4), dp(4));
        String[] segLabels = {"全部", "在售", "已售出", "借款", "应收"};
        segButtons = new TextView[5];
        for (int i = 0; i < 5; i++) {
            final int idx = i;
            TextView b = text(segLabels[i], 13, true, secondary());
            b.setGravity(Gravity.CENTER);
            b.setMinHeight(dp(40));
            b.setBackground(rounded(Color.TRANSPARENT, 999));
            b.setClickable(true);
            b.setOnClickListener(v -> {
                if (filterIndex != idx) { filterIndex = idx; refresh(); }
            });
            segButtons[i] = b;
            LinearLayout.LayoutParams sp = lp(0, dp(40));
            sp.weight = 1f;
            seg.addView(b, sp);
        }
        segContainer.addView(seg, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(segContainer, lp(ViewGroup.LayoutParams.MATCH_PARENT, dp(48)));
        segContainer.post(() -> positionSegThumb(false));
        root.addView(spacer(14));

        listBox = new LinearLayout(this);
        listBox.setOrientation(LinearLayout.VERTICAL);
        root.addView(listBox);
        root.addView(spacer(28));

        // GitHub sync lives on its own page (drawer > 同步管理 / 账户).

        // Floating glass bottom bar
        LinearLayout bar = new LinearLayout(this);
        dockBar = bar;
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(10), dp(10), dp(10), dp(10));
        bar.setBackground(glass(36));
        Button add = pillButton("＋  新增车辆", accent(), onAccent(), v -> showVehicleDialog(null));
        add.setBackground(ripple(glassAccent(999)));
        add.setTextSize(17);
        bar.addView(add, lp(0, dp(56)));
        ((LinearLayout.LayoutParams) add.getLayoutParams()).weight = 1f;

        FrameLayout.LayoutParams barLp = new FrameLayout.LayoutParams(
                tabletMode ? Math.min(dp(640), Math.max(dp(240), screenWidthPx - dp(32))) : ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        barLp.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        barLp.setMargins(dp(16), 0, dp(16), dp(22));
        homePane.addView(bar, barLp);

        // Compact + circle (bottom-right) shown after scrolling up
        fabPlus = text("＋", 28, true, onAccent());
        fabPlus.setGravity(Gravity.CENTER);
        fabPlus.setBackground(ripple(glassAccent(999)));
        fabPlus.setContentDescription("新增车辆");
        fabPlus.setClickable(true);
        fabPlus.setOnClickListener(v -> showVehicleDialog(null));
        pressFeedback(fabPlus);
        fabPlus.setVisibility(View.GONE);
        fabPlus.setAlpha(0f);
        FrameLayout.LayoutParams fabLp = new FrameLayout.LayoutParams(dp(62), dp(62));
        fabLp.gravity = Gravity.BOTTOM | Gravity.END;
        fabLp.setMargins(0, 0, dp(20), dp(24));
        homePane.addView(fabPlus, fabLp);

        // Uniform dim over shifted main content while drawer is open
        // (moves with main, clipped to the rounded frame). One flat
        // veil — the old left-to-right gradient washed the peeked
        // cards patchy gray, worst on the white theme. Light theme
        // gets a whisper of dim; dark themes a deeper one.
        mainScrim = new View(this);
        mainScrim.setBackgroundColor(isLight()
                ? Color.argb(36, 24, 28, 44)
                : Color.argb(82, 6, 8, 20));
        mainScrim.setAlpha(0f);
        mainScrim.setVisibility(View.GONE);
        mainScrim.setClickable(true);
        mainScrim.setOnClickListener(v -> closeDrawer(true));
        mainWrap.addView(mainScrim, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        pageContainer = new PageFrameLayout();
        pageContainer.setVisibility(View.GONE);
        // Standalone pages （设置/同步/多账本/账户） are FULL SCREEN on
        // tablets too, not confined to the right pane.
        frame.addView(pageContainer, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        buildDrawer(frame);
        // Keep system back-gesture from stealing left-edge swipes
        // (drawer on home, edge-swipe back on sub-pages).
        if (android.os.Build.VERSION.SDK_INT >= 29) {
            frame.post(() -> {
                java.util.List<android.graphics.Rect> rects = new java.util.ArrayList<>();
                rects.add(new android.graphics.Rect(0, 0, dp(64), frame.getHeight()));
                frame.setSystemGestureExclusionRects(rects);
            });
        }
        updateDock(false);
        if (currentPage != 0) showPage(currentPage);
        if (splashPending) {
            // White minimalist splash (dark variant in night mode):
            // opaque from the first frame so home never flashes through,
            // matching the Android 12 system splash background/icon.
            splashPending = false;
            frame.setAlpha(1f);
            setContentView(frame);
            showSplash(frame);
        } else if (suppressBuildFade) {
            // Appearance crossfade handles the transition; no fade-in.
            frame.setAlpha(1f);
            setContentView(frame);
        } else {
            frame.setAlpha(0f);
            setContentView(frame);
            frame.animate().alpha(1f).setDuration(340).setInterpolator(EASE_OUT).start();
        }
    }

    private void showSplash(FrameLayout frame) {
        boolean dark = nightMode;
        FrameLayout splash = new FrameLayout(this);
        splash.setBackgroundColor(dark ? Color.rgb(11, 11, 16)
                : Color.rgb(248, 249, 252));
        splash.setClickable(true);
        splash.setOnClickListener(v -> dismissSplash(true));
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        // Wallet icon in its white squircle, as previewed
        FrameLayout iconBox = new FrameLayout(this);
        GradientDrawable iconBg = rounded(Color.WHITE, 30);
        iconBg.setStroke(Math.max(1, dp(1) / 2),
                dark ? Color.argb(0,0,0,0) : Color.rgb(232, 234, 240));
        iconBox.setBackground(iconBg);
        iconBox.setElevation(dp(6));
        ImageView icon = new ImageView(this);
        int iconId = getResources().getIdentifier(
                "ic_launcher_foreground", "drawable", getPackageName());
        if (iconId != 0) icon.setImageResource(iconId);
        iconBox.addView(icon, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        col.addView(iconBox, lp(dp(128), dp(128)));
        col.addView(spacer(30));
        TextView name = text("生意账本", 32, true,
                dark ? Color.WHITE : Color.rgb(32, 36, 48));
        name.setGravity(Gravity.CENTER);
        col.addView(name);
        col.addView(spacer(10));
        TextView slogan = text("余额、车辆与利润，一眼看清", 14, false,
                dark ? Color.rgb(170, 176, 195) : Color.rgb(140, 148, 165));
        slogan.setGravity(Gravity.CENTER);
        col.addView(slogan);
        FrameLayout.LayoutParams colLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        colLp.gravity = Gravity.CENTER;
        colLp.bottomMargin = dp(90); // upper-middle, as previewed
        splash.addView(col, colLp);
        frame.addView(splash, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        splashOverlay = splash;
        // Dark status-bar icons on the white splash (light on dark)
        Window window = getWindow();
        int flags = View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN;
        if (!dark) flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
                | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        window.getDecorView().setSystemUiVisibility(flags);
        col.setAlpha(0f);
        col.setScaleX(0.94f); col.setScaleY(0.94f);
        col.animate().alpha(1f).scaleX(1f).scaleY(1f)
                .setDuration(450).setInterpolator(EASE_OUT).start();
        splashDismissRunnable = () -> dismissSplash(false);
        main.postDelayed(splashDismissRunnable, 900);
    }

    private void dismissSplash(boolean fast) {
        if (splashOverlay == null) return;
        final View splash = splashOverlay;
        splashOverlay = null;
        if (splashDismissRunnable != null) {
            main.removeCallbacks(splashDismissRunnable);
            splashDismissRunnable = null;
        }
        // Restore status-bar icon contrast for the home theme
        Window window = getWindow();
        int flags = View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN;
        if (isLight()) flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
                | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        window.getDecorView().setSystemUiVisibility(flags);
        splash.animate().alpha(0f).setDuration(fast ? 160 : 320)
                .setInterpolator(EASE_OUT)
                .withEndAction(() -> {
                    ViewGroup parent = (ViewGroup) splash.getParent();
                    if (parent != null) parent.removeView(splash);
                }).start();
    }

    private View vDivider() {
        View v = new View(this);
        v.setBackgroundColor(hairlineColor());
        LinearLayout.LayoutParams p = lp(Math.max(1, dp(1) / 2), dp(44));
        p.gravity = Gravity.CENTER_VERTICAL;
        v.setLayoutParams(p);
        return v;
    }

    private TextView balanceCell(LinearLayout row, String label, int dotColor, final String key) {
        LinearLayout cell = new LinearLayout(this);
        cell.setOrientation(LinearLayout.VERTICAL);
        cell.setGravity(Gravity.CENTER);
        cell.setPadding(dp(4), dp(14), dp(4), dp(14));
        cell.setMinimumHeight(dp(72));
        cell.setBackground(ripple(rounded(Color.TRANSPARENT, 18)));
        cell.setClickable(true);
        cell.setOnClickListener(v -> editBalance(label, key));
        pressFeedback(cell);

        LinearLayout labelRow = new LinearLayout(this);
        labelRow.setOrientation(LinearLayout.HORIZONTAL);
        labelRow.setGravity(Gravity.CENTER);
        View dot = new View(this);
        GradientDrawable dotBg = new GradientDrawable();
        dotBg.setShape(GradientDrawable.OVAL);
        dotBg.setColor(dotColor);
        dot.setBackground(dotBg);
        labelRow.addView(dot, lpMargins(dp(8), dp(8), 0, 0, 5, 0));
        labelRow.addView(text(label, 13, true, secondary()));
        cell.addView(labelRow);
        cell.addView(spacer(5));
        TextView amount = fitNumber(text("¥0", 17, true, label()), 17, 11);
        amount.setGravity(Gravity.CENTER);
        cell.addView(amount);

        LinearLayout.LayoutParams p = lp(0, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.weight = 1f;
        row.addView(cell, p);
        return amount;
    }

    private TextView statCard(LinearLayout row, String label, int index) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(14), dp(14), dp(14), dp(14));
        card.setMinimumHeight(dp(84));
        cardify(card, 24);
        card.addView(text(label, 12, true, secondary()));
        card.addView(spacer(6));
        TextView value = fitNumber(text("—", 17, true, label()), 17, 11);
        card.addView(value);
        LinearLayout.LayoutParams p = lpMargins(0, ViewGroup.LayoutParams.WRAP_CONTENT,
                index == 0 ? 0 : 5, 0, index == 2 ? 0 : 5, 0);
        p.weight = 1f;
        row.addView(card, p);
        return value;
    }

    private TextView livingStatCell(LinearLayout row, String label, int index) {
        LinearLayout cell = new LinearLayout(this);
        cell.setOrientation(LinearLayout.VERTICAL);
        // Uniform padding on all three columns so labels/values share
        // baselines and equal widths (dividers sit between columns).
        cell.setPadding(index == 0 ? 0 : dp(12), dp(4),
                index == 2 ? 0 : dp(6), dp(4));
        TextView lab = text(label, 12, true, secondary());
        lab.setSingleLine(true);
        int pencil = label.indexOf('✎');
        if (pencil >= 0) {
            // Subtle editable hint: only the ✎ takes the theme color.
            android.text.SpannableString styled =
                    new android.text.SpannableString(label);
            styled.setSpan(new android.text.style.ForegroundColorSpan(accent()),
                    pencil, pencil + 1, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            styled.setSpan(new android.text.style.RelativeSizeSpan(0.92f),
                    pencil, pencil + 1, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            lab.setText(styled);
        }
        cell.addView(lab);
        cell.addView(spacer(5));
        TextView value = fitNumber(text("—", 17, true, label()), 17, 11);
        cell.addView(value);
        LinearLayout.LayoutParams p = lp(0, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.weight = 1f;
        row.addView(cell, p);
        if (index < 2) row.addView(vDivider());
        return value;
    }

    private String money(double v) { return "¥" + MONEY.format(v); }

    private String signedMoney(double v) {
        return (v > 0 ? "+" : v < 0 ? "−" : "") + money(Math.abs(v));
    }

    /** Magnitude word for the highest place of the grand total,
     *  shown as a small pill next to 总计： 10000 -> 万，
     *  100000 -> 十万， 1000000 -> 百万， 1234567 -> 百万.
     *  Floor magnitude of the absolute value; below 1 (incl. 0)
     *  -> 个. */
    private static String magnitudeUnit(double v) {
        if (Double.isNaN(v) || Double.isInfinite(v)) v = 0;
        double abs = Math.abs(v);
        double[] units = {1e12, 1e11, 1e10, 1e9, 1e8, 1e7, 1e6, 1e5, 1e4, 1e3, 1e2, 1e1};
        String[] names = {"万亿", "千亿", "百亿", "十亿", "亿", "千万",
                          "百万", "十万", "万", "千", "百", "十"};
        for (int i = 0; i < units.length; i++) {
            if (abs >= units[i]) return names[i];
        }
        return "个";
    }

    private static double round2(double v) {
        return Math.round(v * 100.0) / 100.0;
    }

    private String todayStr() {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.CHINA).format(new Date());
    }

    private String currentMonthPrefix() {
        return new SimpleDateFormat("yyyy-MM", Locale.CHINA).format(new Date());
    }

    // Entries are cars by default; type="loan" is money lent out.
    // Loan reuses fields: purchase=借款金额, sale=已收回金额 (null=未收回),
    // refurb=0. Partial repayment keeps the remainder tied up; profit
    // (interest) counts only once repaid in full or more.
    private static boolean isLoan(JSONObject v) {
        return "loan".equals(v.optString("type", "car"));
    }

    // type="receivable" is a car handed over but not yet paid for
    // （应收）: purchase=应收金额， sale=已收金额 (null=0), debtor=欠款人，
    // cost=购买成本 (optional). Only the outstanding remainder counts
    // into 总计 (money already received lives in the balances), and
    // profit counts only once settled and only when cost is known.
    private static boolean isReceivable(JSONObject v) {
        return "receivable".equals(v.optString("type", "car"));
    }

    private static boolean hasCost(JSONObject v) {
        return v.has("cost") && !v.isNull("cost");
    }

    private static boolean receivableSettled(JSONObject v) {
        return isReceivable(v) && v.optDouble("purchase", 0) > 0
                && hasSale(v)
                && v.optDouble("sale", 0) >= v.optDouble("purchase", 0);
    }

    private static boolean hasSale(JSONObject v) {
        return v.has("sale") && !v.isNull("sale");
    }

    private static boolean loanSettled(JSONObject v) {
        return isLoan(v) && hasSale(v)
                && v.optDouble("sale", 0) >= v.optDouble("purchase", 0);
    }

    /** Money tied up in this entry (counts into 车辆金额/总计). */
    private static double tiedAmount(JSONObject v) {
        double purchase = v.optDouble("purchase", 0);
        if (isLoan(v) || isReceivable(v)) {
            double repaid = hasSale(v) ? v.optDouble("sale", 0) : 0;
            return Math.max(0, purchase - repaid);
        }
        return hasSale(v) ? 0 : purchase + v.optDouble("refurb", 0);
    }

    /** Realized profit of this entry (0 while unsold/unsettled). */
    private static double entryProfit(JSONObject v) {
        if (isReceivable(v)) {
            if (!receivableSettled(v) || !hasCost(v)) return 0;
            return Math.max(v.optDouble("sale", 0),
                    v.optDouble("purchase", 0)) - v.optDouble("cost", 0);
        }
        if (!hasSale(v)) return 0;
        double purchase = v.optDouble("purchase", 0);
        if (isLoan(v))
            return loanSettled(v) ? v.optDouble("sale", 0) - purchase : 0;
        return v.optDouble("sale", 0) - purchase - v.optDouble("refurb", 0);
    }

    /** {totalBalance, vehicleAmount, grandTotal, cumulativeProfit, soldCount}
        总计 = 总余额 pool + 车辆金额（在售＋应收） + 借款未收. The three
        accounts are NOT added separately (that would double count). */
    private double[] ledgerTotals(JSONObject ledger) {
        double balanceTotal = totalBalance(ledger);
        double vehicleAmount = 0, loanAmount = 0, profit = 0;
        int sold = 0;
        for (JSONObject v : ledgerVehicles(ledger)) {
            if (isLoan(v)) loanAmount += tiedAmount(v);
            else vehicleAmount += tiedAmount(v);
            profit += entryProfit(v);
            if (!isLoan(v) && !isReceivable(v) && hasSale(v)) sold++;
        }
        return new double[]{balanceTotal, vehicleAmount,
                balanceTotal + vehicleAmount + loanAmount, profit, sold};
    }

    private JSONArray livingEntries(JSONObject ledger) {
        JSONArray arr = ledger.optJSONArray("livingEntries");
        if (arr == null) {
            arr = new JSONArray();
            try { ledger.put("livingEntries", arr); } catch (Exception ignored) { }
        }
        return arr;
    }

    /** Sum of all reconcile differences over the whole ledger cycle
        (positive = money out, negative = money in). */
    private double totalDifference(JSONObject ledger) {
        double sum = 0;
        JSONArray arr = livingEntries(ledger);
        for (int i = 0; i < arr.length(); i++) {
            JSONObject e = arr.optJSONObject(i);
            if (e != null) sum += e.optDouble("amount", 0);
        }
        return sum;
    }

    /** Manual 实际收益 override for a ledger, or null when automatic
        (reconcile-derived) calculation is in use. */
    private Double manualActualProfit(JSONObject ledger) {
        if (ledger == null || !ledger.has("manualActualProfit")
                || ledger.isNull("manualActualProfit")) return null;
        Object v = ledger.opt("manualActualProfit");
        if (!(v instanceof Number)) return null;
        double d = ((Number) v).doubleValue();
        return (Double.isNaN(d) || Double.isInfinite(d)) ? null : d;
    }

    private static void setTextIfChanged(TextView t, String s) {
        if (t != null && !s.contentEquals(t.getText())) t.setText(s);
    }

    private void updateLedgerLabels() {
        setTextIfChanged(homeTitle, currentLedgerName());
        setTextIfChanged(drawerLedgerLabel, "多账本 · " + currentLedgerName());
        if (sidebarTotalView != null)
            setTextIfChanged(sidebarTotalView,
                    money(ledgerTotals(currentLedger())[2]));
    }

    private void refresh() {
        updateLedgerLabels();
        // Skip the full list rebuild when nothing that affects it has
        // changed (e.g. returning home from a page, closing the drawer,
        // a debounced search refresh landing after Enter already did it).
        String signature = dataRevision + "|" + data.optString("currentLedgerId", "")
                + "|" + searchQuery + "|" + filterIndex + "|" + themeIndex
                ;
        if (signature.equals(lastRefreshSignature)) return;
        lastRefreshSignature = signature;
        JSONObject b = balances();
        setTextIfChanged(balanceWechat, money(b.optDouble("wechat", 0)));
        setTextIfChanged(balanceAlipay, money(b.optDouble("alipay", 0)));
        setTextIfChanged(balanceBank, money(b.optDouble("bank", 0)));
        double balanceTotal = totalBalance(currentLedger());
        setTextIfChanged(totalBalanceView, money(balanceTotal));

        List<JSONObject> vs = new ArrayList<>();
        JSONArray arr = vehicles();
        for (int i = 0; i < arr.length(); i++) {
            JSONObject v = arr.optJSONObject(i);
            if (v != null) vs.add(v);
        }
        Collections.sort(vs, (a, c) -> c.optString("date", "").compareTo(a.optString("date", "")));

        double profit = 0, occupied = 0, receivableOut = 0;
        double unsoldAmount = 0, soldProfit = 0, loanOut = 0;
        int sold = 0, receivableOpen = 0, unsoldCount = 0, loanOpen = 0;
        for (JSONObject v : vs) {
            if (isReceivable(v)) {
                receivableOut += tiedAmount(v);
                if (!receivableSettled(v)) receivableOpen++;
            } else if (!isLoan(v)) occupied += tiedAmount(v);
            profit += entryProfit(v);
            if (!isLoan(v) && !isReceivable(v) && hasSale(v)) {
                sold++;
                soldProfit += entryProfit(v);
            }
            if (!isLoan(v) && !isReceivable(v) && !hasSale(v)) {
                unsoldCount++;
                unsoldAmount += tiedAmount(v);
            }
            if (isLoan(v)) {
                loanOut += tiedAmount(v);
                if (!loanSettled(v)) loanOpen++;
            }
        }
        setTextIfChanged(profitView, (profit > 0 ? "+" : "") + money(profit));
        profitView.setTextColor(profit < 0 ? RED : GREEN_DARK);
        // 车辆金额 = 在售 + 应收未收；借款未收单独计入总计.
        double vehicleAmount = occupied + receivableOut;
        setTextIfChanged(occupiedView, money(vehicleAmount));
        double grandTotal = balanceTotal + vehicleAmount + loanOut;
        setTextIfChanged(grandTotalView, money(grandTotal));
        setTextIfChanged(grandTotalUnitView, magnitudeUnit(grandTotal));
        setTextIfChanged(breakdownView, "总余额 " + money(balanceTotal)
                + " ＋ 车辆金额（在售＋应收） " + money(vehicleAmount)
                + (loanOut > 0 ? " ＋ 借款 " + money(loanOut) : ""));
        setTextIfChanged(soldView, sold + " 台");
        setTextIfChanged(countPill, "共 " + vs.size() + " 条");

        // Whole ledger cycle: 理论收益 − 实际收益 = 差额
        // 理论收益 = 累计利润. 实际收益 is either the manual value the
        // user filled in for hand checking (差额 then derives from it
        // and moves as 理论收益 changes), or automatic:
        // 实际收益 = 理论收益 − 累计差额 from reconciliation.
        JSONObject ledger = currentLedger();
        double theory = profit;
        JSONObject rec = ledger.optJSONObject("lastReconcile");
        Double manualActual = manualActualProfit(ledger);
        setTextIfChanged(theoryProfitView, signedMoney(theory));
        theoryProfitView.setTextColor(theory < 0 ? RED : GREEN_DARK);
        if (manualActual != null) {
            double actual = manualActual;
            double diff = round2(theory - actual);
            setTextIfChanged(actualProfitView, signedMoney(actual));
            actualProfitView.setTextColor(actual < 0 ? RED : label());
            setTextIfChanged(diffView, signedMoney(diff));
            diffView.setTextColor(diff > 0 ? ORANGE : GREEN_DARK);
            setTextIfChanged(livingHintView,
                    "实际收益为手动填写 · 理论收益 − 实际收益 = 差额"
                            + (rec != null
                                    ? " · 上次对账：" + rec.optString("date", "—")
                                    : ""));
        } else if (rec == null) {
            setTextIfChanged(actualProfitView, "—");
            actualProfitView.setTextColor(secondary());
            setTextIfChanged(diffView, "—");
            diffView.setTextColor(secondary());
            setTextIfChanged(livingHintView,
                    "尚未对账。先把三个余额改成实际数字（总余额会自动对齐）、车辆买卖录完，"
                            + "点「对账」设一个起点；也可以点「实际收益」手动填写，"
                            + "差额会按理论收益 − 实际收益自动算出。");
        } else {
            double diff = totalDifference(ledger);
            double actual = theory - diff;
            setTextIfChanged(actualProfitView, signedMoney(actual));
            actualProfitView.setTextColor(actual < 0 ? RED : label());
            setTextIfChanged(diffView, signedMoney(diff));
            diffView.setTextColor(diff > 0 ? ORANGE : GREEN_DARK);
            setTextIfChanged(livingHintView,
                    "上次对账：" + rec.optString("date", "—")
                            + " · 理论收益 − 实际收益 = 差额 · 点实际收益可手动填写");
        }

        listBox.removeAllViews();
        for (SwipeRow sr : swipeRows) if (sr.animator != null) sr.animator.cancel();
        swipeRows.clear();
        openSwipeRow = null;
        draggingSwipeRow = null;
        firstMatchView = null;
        if (segButtons != null && lastFilterIndex != filterIndex) {
            for (int i = 0; i < segButtons.length; i++)
                segButtons[i].setTextColor(i == filterIndex ? onAccent() : secondary());
            positionSegThumb(lastFilterIndex != -1);
            lastFilterIndex = filterIndex;
        }
        if (searchClear != null)
            searchClear.setVisibility(searchQuery.isEmpty() ? View.GONE : View.VISIBLE);
        List<JSONObject> shown = new ArrayList<>();
        String queryLower = searchQuery.toLowerCase(Locale.ROOT);
        for (JSONObject v : vs) {
            boolean loan = isLoan(v);
            boolean recEntry = isReceivable(v);
            boolean soldV = hasSale(v);
            if (filterIndex == 1 && (loan || recEntry || soldV)) continue;
            if (filterIndex == 2 && (loan || recEntry || !soldV)) continue;
            if (filterIndex == 3 && !loan) continue;
            if (filterIndex == 4 && !recEntry) continue;
            if (queryLower.isEmpty()
                    || v.optString("name", "").toLowerCase(Locale.ROOT)
                            .contains(queryLower)
                    || v.optString("debtor", "").toLowerCase(Locale.ROOT)
                            .contains(queryLower)) shown.add(v);
        }
        // Summary total card for each category (same style/position):
        // 在售 orange, 已售 green, 借款 purple, 应收 rose.
        if (filterIndex == 1) {
            addSummaryCard("在售总计", money(unsoldAmount),
                    isLight() ? Color.rgb(204, 102, 0) : ORANGE,
                    unsoldCount + " 台在售");
        } else if (filterIndex == 2) {
            addSummaryCard("已售利润总计",
                    (soldProfit > 0 ? "+" : "") + money(soldProfit),
                    soldProfit < 0 ? RED
                            : (isLight() ? Color.rgb(24, 138, 61) : GREEN_DARK),
                    sold + " 台已售");
        } else if (filterIndex == 3) {
            addSummaryCard("借款总计", money(loanOut), loanColor(),
                    loanOpen + " 笔未结清");
        } else if (filterIndex == 4) {
            addSummaryCard("应收总计", money(receivableOut), receivableColor(),
                    receivableOpen + " 笔未结清");
        }
        if (shown.isEmpty()) {
            LinearLayout empty = new LinearLayout(this);
            empty.setOrientation(LinearLayout.VERTICAL);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(dp(24), dp(32), dp(24), dp(32));
            cardify(empty, 28);
            TextView icon = text("🚗", 34, false, label());
            icon.setGravity(Gravity.CENTER);
            empty.addView(icon);
            empty.addView(spacer(10));
            TextView t1 = text(searchQuery.isEmpty() && filterIndex == 0 ? "暂无记录" : "没有找到匹配的记录", 17, true, label());
            t1.setGravity(Gravity.CENTER);
            empty.addView(t1);
            empty.addView(spacer(6));
            TextView t2 = text(searchQuery.isEmpty() ? "点下方「新增车辆」，记下第一辆车。" : "换个关键词试试，或清除搜索。", 14, false, secondary());
            t2.setGravity(Gravity.CENTER);
            empty.addView(t2);
            listBox.addView(empty);
            firstMatchView = empty;
        }
        String lastMonth = "";
        // Vehicle cards are a single full-width column everywhere:
        // on tablets they fill the right pane (summary stays in the
        // left column), same as the phone list.
        for (final JSONObject v : shown) {
            String date = v.optString("date", "");
            String month = date.length() >= 7 ? date.substring(0, 7) : "未知日期";
            if (!month.equals(lastMonth)) {
                lastMonth = month;
                TextView monthLabel = text(monthLabel(month), 13, true, secondary());
                monthLabel.setPadding(dp(6), dp(16), dp(6), dp(8));
                listBox.addView(monthLabel);
            }
            View rowView = vehicleCard(v);
            if (firstMatchView == null) firstMatchView = rowView;
            listBox.addView(rowView);
        }
    }

    /**
     * Enter in the search bar: hide the keyboard and slide to the first
     * matching vehicle, briefly highlighting it so the eye lands on it.
     * No match -> toast + slide to the empty-state card.
     */
    private long lastSearchSubmitAt = 0;

    private void submitSearch() {
        if (searchInput == null) return;
        // IME action + key event can both fire for one Enter press.
        long now = System.currentTimeMillis();
        if (now - lastSearchSubmitAt < 350) return;
        lastSearchSubmitAt = now;
        String q = searchInput.getText().toString().trim();
        searchQuery = q;
        if (searchRefreshRunnable != null) {
            main.removeCallbacks(searchRefreshRunnable);
            searchRefreshRunnable = null;
        }
        refresh(); // no-op if the list already reflects this query
        // Hide keyboard + drop focus (search pill may then shrink to the search circle
        // as the list slides, same as manual scrolling).
        android.view.inputmethod.InputMethodManager imm =
                (android.view.inputmethod.InputMethodManager)
                        getSystemService(INPUT_METHOD_SERVICE);
        if (imm != null) imm.hideSoftInputFromWindow(searchInput.getWindowToken(), 0);
        searchInput.clearFocus();
        if (q.isEmpty()) {
            if (homeScroll != null) homeScroll.smoothScrollTo(0, 0);
            return;
        }
        boolean hasMatch = !swipeRows.isEmpty();
        if (!hasMatch) toast("没有找到匹配的记录");
        scheduleSearchScroll(hasMatch);
    }

    /** Smooth-scroll so the first search match sits just below the header. */
    private void scheduleSearchScroll(final boolean highlight) {
        if (searchScrollRunnable != null) main.removeCallbacks(searchScrollRunnable);
        searchScrollRunnable = () -> {
            if (homeScroll == null || firstMatchView == null || currentPage != 0) return;
            if (searchQuery.isEmpty()) return;
            // Position of match relative to scroll content
            int y = 0;
            View v = firstMatchView;
            while (v != null && v != homeScroll) {
                y += v.getTop();
                android.view.ViewParent parent = v.getParent();
                v = parent instanceof View ? (View) parent : null;
                if (v != null && v.getParent() == homeScroll) { y += v.getTop(); break; }
            }
            int target = Math.max(0, y - dp(112));
            homeScroll.smoothScrollTo(0, target);
            if (highlight) highlightMatch(firstMatchView);
        };
        // Short delay so the rebuilt list is laid out and the keyboard
        // resize settles before measuring the target position.
        main.postDelayed(searchScrollRunnable, 90);
    }

    /** Brief theme-coloured glow pulse over the matched vehicle card. */
    private void highlightMatch(View row) {
        if (!(row instanceof FrameLayout)) return;
        final FrameLayout frame = (FrameLayout) row;
        final View glow = new View(this);
        GradientDrawable bg = rounded(accentAlpha(46), 26);
        bg.setStroke(Math.max(1, dp(2)), accentAlpha(220));
        glow.setBackground(bg);
        glow.setClickable(false);
        glow.setFocusable(false);
        glow.setAlpha(0f);
        frame.addView(glow, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        glow.animate().alpha(1f).setDuration(240).setInterpolator(EASE_OUT)
                .withEndAction(() -> glow.animate().alpha(0f)
                        .setStartDelay(280).setDuration(700).setInterpolator(EASE_OUT)
                        .withEndAction(() -> frame.removeView(glow)).start())
                .start();
    }

    /** Slide the segmented-control thumb to the selected segment. */
    private void positionSegThumb(boolean animate) {
        if (segContainer == null || segThumb == null) return;
        int w = segContainer.getWidth();
        if (w <= 0) { segContainer.post(() -> positionSegThumb(animate)); return; }
        int segW = (w - dp(8)) / segButtons.length;
        ViewGroup.LayoutParams p = segThumb.getLayoutParams();
        if (p.width != segW) { p.width = segW; segThumb.setLayoutParams(p); }
        float target = filterIndex * segW;
        segThumb.animate().cancel();
        if (animate) {
            segThumb.animate().translationX(target).setDuration(340)
                    .setInterpolator(EASE_OUT).start();
        } else {
            segThumb.setTranslationX(target);
        }
    }

    /** Category summary card at top of the filtered list. */
    private void addSummaryCard(String title, String amount, int color,
                                String rightText) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(20), dp(16), dp(20), dp(16));
        cardify(card, 28);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.addView(text(title, 13, false, secondary()));
        col.addView(spacer(4));
        col.addView(fitNumber(text(amount, 28, true, color), 28, 16));
        card.addView(col, lp(0, ViewGroup.LayoutParams.WRAP_CONTENT));
        ((LinearLayout.LayoutParams) col.getLayoutParams()).weight = 1f;
        card.addView(text(rightText, 14, true, color));
        listBox.addView(card, lpMargins(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 14));
    }

    private boolean viewContainsRaw(View v, MotionEvent ev) {
        if (v == null || v.getVisibility() != View.VISIBLE) return false;
        v.getLocationOnScreen(tmpLoc);
        float x = ev.getRawX(), y = ev.getRawY();
        return x >= tmpLoc[0] && x <= tmpLoc[0] + v.getWidth()
                && y >= tmpLoc[1] && y <= tmpLoc[1] + v.getHeight();
    }

    /** Switch filter tab with direction-aware list slide/fade; the
        segmented thumb slides via refresh(). dir +1 = next, -1 = prev. */
    private void switchFilterTab(int dir) {
        int target = filterIndex + dir;
        if (target < 0 || target > 4 || tabSwipeAnimating) {
            // Edge: gentle bounce back, no wrap-around.
            if (listBox != null) listBox.animate().translationX(0f).alpha(1f)
                    .setDuration(220).setInterpolator(EASE_OUT).start();
            return;
        }
        tabSwipeAnimating = true;
        if (listBox == null) {
            filterIndex = target;
            refresh();
            tabSwipeAnimating = false;
            return;
        }
        listBox.animate().cancel();
        listBox.animate().translationX(-dir * dp(56)).alpha(0f)
                .setDuration(130).setInterpolator(EASE_OUT)
                .withEndAction(() -> {
                    filterIndex = target;
                    refresh();
                    listBox.setTranslationX(dir * dp(56));
                    listBox.setAlpha(0f);
                    listBox.animate().translationX(0f).alpha(1f)
                            .setDuration(240).setInterpolator(EASE_OUT)
                            .withEndAction(() -> tabSwipeAnimating = false)
                            .start();
                }).start();
    }

    private String monthLabel(String ym) {
        if (ym.length() == 7) {
            try {
                int m = Integer.parseInt(ym.substring(5, 7));
                return ym.substring(0, 4) + " 年 " + m + " 月";
            } catch (Exception ignored) { }
        }
        return ym;
    }

    private View vehicleCard(final JSONObject v) {
        double purchase = v.optDouble("purchase", 0);
        double refurb = v.optDouble("refurb", 0);
        boolean isSold = hasSale(v);
        boolean loan = isLoan(v);
        boolean rec = isReceivable(v);
        boolean settled = loan ? loanSettled(v) : receivableSettled(v);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(20), dp(16), dp(20), dp(16));
        card.setBackground(null); // the row's single shape is the surface
        card.setElevation(0);

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView name = text(v.optString("name", loan ? "未命名借款" : rec ? "未命名应收" : "未命名车辆"), 18, true, label());
        name.setSingleLine(true);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        top.addView(name, lp(0, ViewGroup.LayoutParams.WRAP_CONTENT));
        ((LinearLayout.LayoutParams) name.getLayoutParams()).weight = 1f;
        String badgeText = rec ? (settled ? "已结清" : "应收")
                : loan ? (settled ? "借款 · 已结清" : "借款 · 未结清")
                : (isSold ? "已售出" : "在售");
        int badgeColor = rec ? (settled ? GREEN_DARK : receivableColor())
                : loan ? (settled ? GREEN_DARK : loanColor())
                : (isSold ? GREEN_DARK : Color.rgb(255, 190, 90));
        int badgeBg = rec ? (settled ? Color.argb(34, 52, 199, 89)
                        : withAlpha(receivableColor(), 40))
                : loan ? (settled ? Color.argb(34, 52, 199, 89)
                        : withAlpha(loanColor(), 40))
                : (isSold ? Color.argb(34, 52, 199, 89) : Color.argb(36, 255, 149, 0));
        TextView badge = text(badgeText, 12, true, badgeColor);
        badge.setBackground(rounded(badgeBg, 999));
        badge.setPadding(dp(10), dp(4), dp(10), dp(4));
        top.addView(badge);
        card.addView(top);
        card.addView(spacer(4));
        String debtor = v.optString("debtor", "").trim();
        TextView dateView = text(v.optString("date", "")
                + (rec && !debtor.isEmpty() ? " · 欠款人 " + debtor : ""),
                13, false, secondary());
        dateView.setSingleLine(true);
        card.addView(dateView);
        card.addView(spacer(14));
        card.addView(hairline());
        card.addView(spacer(14));

        LinearLayout details = new LinearLayout(this);
        details.setOrientation(LinearLayout.HORIZONTAL);
        if (rec) {
            double got = isSold ? v.optDouble("sale", 0) : 0;
            detailCell(details, "应收金额", money(purchase), label());
            detailCell(details, "已收", money(got), GREEN_DARK);
            if (settled && hasCost(v)) {
                double p = entryProfit(v);
                detailCell(details, "利润", (p > 0 ? "+" : "") + money(p),
                        p < 0 ? RED : GREEN_DARK);
            } else {
                detailCell(details, "还差",
                        money(Math.max(0, purchase - got)),
                        settled ? GREEN_DARK : receivableColor());
            }
        } else if (loan) {
            double repaid = isSold ? v.optDouble("sale", 0) : 0;
            detailCell(details, "借款金额", money(purchase), label());
            detailCell(details, "已收回", money(repaid), label());
            if (settled) {
                double p = repaid - purchase;
                detailCell(details, "利润", (p > 0 ? "+" : "") + money(p),
                        p < 0 ? RED : GREEN_DARK);
            } else {
                detailCell(details, "未收回", money(Math.max(0, purchase - repaid)), loanColor());
            }
        } else {
            detailCell(details, "购买价格", money(purchase), label());
            detailCell(details, "整备支出", money(refurb), label());
            if (isSold) {
                double sale = v.optDouble("sale", 0);
                double p = sale - purchase - refurb;
                detailCell(details, "售出价格", money(sale), label());
                detailCell(details, "利润", (p > 0 ? "+" : "") + money(p), p < 0 ? RED : GREEN_DARK);
            } else {
                detailCell(details, "已投入", money(purchase + refurb), ORANGE);
            }
        }
        card.addView(details);

        // ONE-LAYER swipe-to-delete: the row is a single rounded-rect
        // shape. Swiping left stretches a red 删除 segment out of its
        // right edge (StretchRowLayout draws it as part of the same
        // silhouette) while the content above compresses into the
        // remaining glass portion. Nothing slides over anything else,
        // so there is no seam or corner mismatch to fit.
        StretchRowLayout row = new StretchRowLayout();
        row.setLayoutParams(lpMargins(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 12));
        row.addView(card, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        final SwipeRow sr = new SwipeRow(row, card, v);
        swipeRows.add(sr);
        row.setClickable(true);
        row.setFocusable(true);
        updateSwipeRowDescription(sr);
        row.setOnTouchListener((view, ev) -> {
            if (ev.getAction() == MotionEvent.ACTION_DOWN) {
                sr.lastTapX = ev.getX();
                view.animate().alpha(0.88f).setDuration(120)
                        .setInterpolator(EASE_OUT).start();
            } else if (ev.getAction() == MotionEvent.ACTION_UP
                    || ev.getAction() == MotionEvent.ACTION_CANCEL) {
                view.animate().alpha(1f).setDuration(260)
                        .setInterpolator(EASE_OUT).start();
            }
            return false; // never consume: click + dispatch gestures work
        });
        row.setOnClickListener(view -> {
            float tapX = sr.lastTapX;
            sr.lastTapX = -1f;
            float boundary = row.getWidth() - sr.reveal;
            boolean exposed = sr.reveal > swipeDeleteWidth() / 2f;
            // Tap on the stretched red segment deletes; an accessibility
            // activation (no tap position) while exposed does the same.
            if (exposed && (tapX < 0f || tapX >= boundary)) {
                confirmDelete(v);
                return;
            }
            // Tap on the glass portion of an open row closes it.
            if (openSwipeRow == sr || sr.reveal > dp(8)) {
                closeSwipeRow(true);
                return;
            }
            showVehicleDialog(v);
        });
        return row;
    }

    /** Resting width of the stretched red 删除 segment. */
    private int swipeDeleteWidth() { return swipeDeleteWPx; }
    /** Max rubber-band stretch past the resting width while dragging. */
    private int swipeRubberMax() { return swipeRubberWPx; }

    private static float clamp01(float v) {
        return v < 0f ? 0f : (v > 1f ? 1f : v);
    }

    private static int lerpColor(int from, int to, float t) {
        t = clamp01(t);
        return Color.rgb(
                Math.round(Color.red(from) + (Color.red(to) - Color.red(from)) * t),
                Math.round(Color.green(from) + (Color.green(to) - Color.green(from)) * t),
                Math.round(Color.blue(from) + (Color.blue(to) - Color.blue(from)) * t));
    }

    /** Accessibility description follows the row state: closed rows
        advertise edit + swipe; exposed rows advertise delete. */
    private void updateSwipeRowDescription(SwipeRow sr) {
        String name = sr.vehicle.optString("name", "未命名记录");
        sr.row.setContentDescription(sr.deleteExposed
                ? name + "，删除已展开，点按右侧删除，点按左侧关闭"
                : name + "，点按修改，左滑删除");
    }

    /** Single place that stretches a swipe row. revealPx is the width
        of the red segment grown from the row's own right edge; the
        glass portion shrinks by the same amount and the content's
        right padding grows with it, so content compresses left inside
        the one silhouette. Drag, spring snap and rubber-band all go
        through here, sharing one continuous motion. */
    private void applySwipeReveal(SwipeRow sr, float revealPx) {
        if (sr == null) return;
        float maxReveal = swipeDeleteWidth() + swipeRubberMax();
        // Display clamp: spring overshoot can stretch a hair past the
        // cap (within the rubber allowance) but never expose a gap,
        // and closing overshoot stops exactly at shut.
        float shown = Math.max(0f, Math.min(maxReveal, revealPx));
        sr.reveal = shown;
        sr.row.setRevealPx(shown);
        // Padding changes request a layout pass; step it in 2px
        // increments (final exact value always applied at rest) so a
        // spring/drag does not relayout on sub-pixel frames.
        int padRight = cardPadHPx + Math.round(shown);
        boolean atRest = shown == 0f || shown == swipeDeleteWidth();
        if (padRight != sr.lastContentPadRight
                && (atRest || Math.abs(padRight - sr.lastContentPadRight) >= 2)) {
            sr.lastContentPadRight = padRight;
            sr.content.setPadding(cardPadHPx, cardPadVPx, padRight, cardPadVPx);
        }
        boolean exposed = shown > swipeDeleteWidth() / 2f;
        if (exposed != sr.deleteExposed) {
            sr.deleteExposed = exposed;
            updateSwipeRowDescription(sr);
        }
    }

    private void animateSwipeRow(SwipeRow sr, float targetReveal, boolean animate) {
        animateSwipeRow(sr, targetReveal, animate, 0f);
    }

    /** Snap open/closed with real spring physics (as v2.2): the row
        carries the finger's fling velocity into the spring, overshoots
        a hair — the red segment stretching slightly past its resting
        width — and settles with a damped bounce. Opening is a touch
        springier than closing; rubber-band overdrag springs back the
        same way. */
    private void animateSwipeRow(final SwipeRow sr, final float targetReveal,
                                 boolean animate, float fingerVelocity) {
        if (sr == null) return;
        if (sr.animator != null) { sr.animator.cancel(); sr.animator = null; }
        if (targetReveal == 0f && openSwipeRow == sr) openSwipeRow = null;
        if (targetReveal != 0f) openSwipeRow = sr;
        if (!animate) {
            applySwipeReveal(sr, targetReveal);
            return;
        }
        // Spring state: reveal width (px), reveal velocity (px/s).
        // Reveal grows as the finger moves left, hence the sign flip.
        final float[] state = {sr.reveal,
                Math.max(-dp(2600), Math.min(dp(2600), -fingerVelocity))};
        final float omega = targetReveal > 0f ? 20f : 21f;   // natural frequency
        final float zeta = targetReveal > 0f ? 0.72f : 0.85f; // damping ratio
        final long[] lastPlayTime = {-1L};
        final ValueAnimator spring = ValueAnimator.ofFloat(0f, 1f);
        spring.setDuration(900); // hard cap; normally settles far sooner
        spring.setInterpolator(new android.view.animation.LinearInterpolator());
        spring.addUpdateListener(a -> {
            long now = a.getCurrentPlayTime();
            if (lastPlayTime[0] < 0) { lastPlayTime[0] = now; return; }
            float dt = Math.min(0.032f, (now - lastPlayTime[0]) / 1000f);
            lastPlayTime[0] = now;
            if (dt <= 0f) return;
            // Semi-implicit Euler in substeps for a stable spring.
            int steps = 4;
            float h = dt / steps;
            for (int k = 0; k < steps; k++) {
                float accel = -omega * omega * (state[0] - targetReveal)
                        - 2f * zeta * omega * state[1];
                state[1] += accel * h;
                state[0] += state[1] * h;
            }
            applySwipeReveal(sr, state[0]);
            if (Math.abs(state[0] - targetReveal) < 0.4f
                    && Math.abs(state[1]) < dp(6)) {
                applySwipeReveal(sr, targetReveal); // land exactly
                a.cancel();
            }
        });
        spring.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator animation) {
                if (sr.animator == spring) sr.animator = null;
            }
            @Override public void onAnimationCancel(android.animation.Animator animation) {
                if (sr.animator == spring) sr.animator = null;
            }
        });
        sr.animator = spring;
        spring.start();
    }

    private void closeSwipeRow(boolean animate) {
        if (openSwipeRow != null) animateSwipeRow(openSwipeRow, 0f, animate);
    }

    private SwipeRow swipeRowAt(MotionEvent ev) {
        if (listBox == null || swipeRows.isEmpty()) return null;
        // Rows are direct children of listBox; resolve each row's
        // position relative to listBox by walking up its parent chain.
        listBox.getLocationOnScreen(tmpLoc);
        float x = ev.getRawX() - tmpLoc[0];
        float y = ev.getRawY() - tmpLoc[1];
        if (x < 0 || y < 0 || x > listBox.getWidth()) return null;
        for (SwipeRow sr : swipeRows) {
            View row = sr.row;
            if (row.getVisibility() != View.VISIBLE) continue;
            int left = 0, top = 0;
            View v = row;
            while (v != null && v != listBox) {
                left += v.getLeft();
                top += v.getTop();
                android.view.ViewParent parent = v.getParent();
                v = parent instanceof View ? (View) parent : null;
            }
            if (y >= top && y <= top + row.getHeight()
                    && x >= left && x <= left + row.getWidth())
                return sr;
        }
        return null;
    }

    private void detailCell(LinearLayout row, String label, String value, int valueColor) {
        LinearLayout cell = new LinearLayout(this);
        cell.setOrientation(LinearLayout.VERTICAL);
        TextView lab = text(label, 12, false, secondary());
        lab.setSingleLine(true);
        lab.setEllipsize(android.text.TextUtils.TruncateAt.END);
        cell.addView(lab);
        cell.addView(spacer(4));
        TextView val = fitNumber(text(value, 15, true, valueColor), 15, 10);
        cell.addView(val);
        LinearLayout.LayoutParams p = lp(0, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.weight = 1f;
        row.addView(cell, p);
    }

    // ---------- Glass dialogs ----------
    private interface DialogAction { void run(Dialog d); }

    private void showGlassDialog(String title, View content, String primaryText, int primaryColor,
                                 DialogAction primary, String secondaryText, DialogAction secondary,
                                 String cancelText) {
        showGlassDialog(title, content, primaryText, primaryColor, primary,
                secondaryText, secondary, cancelText, false);
    }

    private Dialog showGlassDialog(String title, View content, String primaryText, int primaryColor,
                                 DialogAction primary, String secondaryText, DialogAction secondary,
                                 String cancelText, boolean bottomSheet) {
        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout sheet = new LinearLayout(this);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setPadding(dp(24), dp(24), dp(24), dp(20));
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.RECTANGLE);
        bg.setColors(isSolid() || nightMode ? new int[]{solidCard(), solidCard()} : isLight() ? new int[]{Color.WHITE, Color.WHITE} : new int[]{Color.argb(238,44,48,84), Color.argb(228,30,32,62)}); bg.setOrientation(GradientDrawable.Orientation.TL_BR);
        bg.setCornerRadius(dp(30));
        bg.setStroke(Math.max(1, dp(1)), isLight() ? Color.rgb(216,216,222) : Color.argb(96, 255, 255, 255));
        sheet.setBackground(bg);

        if (bottomSheet) {
            View grabber = new View(this);
            grabber.setBackground(rounded(isLight() ? Color.argb(90,60,60,67) : Color.argb(110, 255, 255, 255), 999));
            LinearLayout.LayoutParams gp = lp(dp(44), dp(5));
            gp.gravity = Gravity.CENTER_HORIZONTAL;
            gp.setMargins(0, 0, 0, dp(16));
            sheet.addView(grabber, gp);
        }
        sheet.addView(text(title, 21, true, label()));
        sheet.addView(spacer(8));
        sheet.addView(content);
        sheet.addView(spacer(20));

        if (primaryText != null) {
            Button primaryBtn = pillButton(primaryText, primaryColor, fgOn(primaryColor), v -> {
                if (primary != null) primary.run(dialog);
            });
            sheet.addView(primaryBtn, lp(ViewGroup.LayoutParams.MATCH_PARENT, dp(54)));
        }
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        boolean hasRow = false;
        if (secondaryText != null) {
            Button sec = pillButton(secondaryText, Color.argb(52, 255, 80, 80), Color.rgb(255,120,120), v -> {
                if (secondary != null) secondary.run(dialog);
            });
            row.addView(sec, lpMargins(0, dp(50), 0, 10, 5, 0));
            ((LinearLayout.LayoutParams) sec.getLayoutParams()).weight = 1f;
            hasRow = true;
        }
        if (cancelText != null) {
            Button cancel = pillButton(cancelText, isLight() ? Color.rgb(242,242,247) : Color.argb(48, 255, 255, 255), label(), v -> dialog.dismiss());
            row.addView(cancel, lpMargins(0, dp(50), secondaryText != null ? 5 : 0, 10, 0, 0));
            ((LinearLayout.LayoutParams) cancel.getLayoutParams()).weight = 1f;
            hasRow = true;
        }
        if (hasRow) sheet.addView(row);

        if (bottomSheet) {
            // Left-edge swipe dismisses the sheet back to the previous
            // level: a transparent 40dp edge strip follows the finger,
            // sliding the sheet right; fling/past-threshold dismisses
            // with a slide-out, a short swipe springs back.
            FrameLayout wrapper = new FrameLayout(this);
            wrapper.addView(sheet, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
            View edge = new View(this);
            edge.setContentDescription("右滑关闭");
            final float[] down = new float[3]; // x, y, time
            final boolean[] dragging = {false};
            edge.setOnTouchListener((v, ev) -> {
                int act = ev.getActionMasked();
                if (act == MotionEvent.ACTION_DOWN) {
                    down[0] = ev.getRawX(); down[1] = ev.getRawY();
                    down[2] = ev.getEventTime();
                    dragging[0] = false;
                    sheet.animate().cancel();
                    return true;
                }
                float dx = ev.getRawX() - down[0];
                float dy = ev.getRawY() - down[1];
                if (act == MotionEvent.ACTION_MOVE) {
                    if (!dragging[0] && dx > touchSlopPx
                            && dx > Math.abs(dy) * 1.15f)
                        dragging[0] = true;
                    if (dragging[0])
                        sheet.setTranslationX(Math.max(0f, dx - touchSlopPx));
                    return true;
                }
                if (act == MotionEvent.ACTION_UP
                        || act == MotionEvent.ACTION_CANCEL) {
                    if (dragging[0]) {
                        float dt = Math.max(1f, ev.getEventTime() - down[2]);
                        float velocity = dx / dt * 1000f;
                        boolean dismiss = act != MotionEvent.ACTION_CANCEL
                                && (dx > dp(72) || velocity > dp(420));
                        if (dismiss) {
                            sheet.animate()
                                    .translationX(getResources()
                                            .getDisplayMetrics().widthPixels)
                                    .setDuration(280).setInterpolator(EASE_IN_OUT)
                                    .withEndAction(dialog::dismiss).start();
                        } else {
                            sheet.animate().translationX(0f).setDuration(320)
                                    .setInterpolator(EASE_OUT).start();
                        }
                    }
                    dragging[0] = false;
                    return true;
                }
                return false;
            });
            FrameLayout.LayoutParams edgeLp = new FrameLayout.LayoutParams(
                    dp(40), ViewGroup.LayoutParams.MATCH_PARENT);
            edgeLp.gravity = Gravity.START;
            wrapper.addView(edge, edgeLp);
            if (android.os.Build.VERSION.SDK_INT >= 29) {
                wrapper.post(() -> {
                    java.util.List<android.graphics.Rect> rects =
                            new java.util.ArrayList<>();
                    rects.add(new android.graphics.Rect(0, 0, dp(40),
                            wrapper.getHeight()));
                    wrapper.setSystemGestureExclusionRects(rects);
                });
            }
            dialog.setContentView(wrapper);
        } else {
            dialog.setContentView(sheet);
        }
        Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawableResource(android.R.color.transparent);
            WindowManager.LayoutParams attrs = w.getAttributes();
            int winW = getResources().getDisplayMetrics().widthPixels;
            attrs.width = bottomSheet
                    ? Math.min(winW, dp(640))
                    : Math.min(winW - dp(36), dp(560));
            if (bottomSheet) attrs.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
            attrs.dimAmount = 0.32f;
            w.setAttributes(attrs);
            w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
        dialog.show();
        if (bottomSheet) {
            sheet.setTranslationY(dp(420));
            sheet.animate().translationY(0f).setDuration(380)
                    .setInterpolator(EASE_OUT).start();
        }
        return dialog;
    }

    private void editBalance(String label, final String key) {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.addView(fieldLabel(label + "余额（元）"));
        TextView note = text("保存后，总余额会按微信＋支付宝＋银行卡重新对齐。",
                13, false, secondary());
        note.setLineSpacing(dp(3), 1f);
        final EditText e = input(label + "余额（元）", trimNum(balances().optDouble(key, 0)), true, false);
        e.setTextSize(20);
        form.addView(e, lp(ViewGroup.LayoutParams.MATCH_PARENT, dp(56)));
        form.addView(spacer(8));
        form.addView(note);
        showGlassDialog("修改" + label + "余额", form, "保存", accent(), d -> {
            try {
                balances().put(key, parseMoney(e.getText().toString()));
                // Realign the pool to the three real accounts.
                currentLedger().put("totalBalance",
                        round2(accountSum(currentLedger())));
                saveLocal(true);
                refresh();
                if (currentPage == 1) showPage(1);
                d.dismiss();
            } catch (Exception ex) { toast("金额格式不正确"); }
        }, null, null, "取消");
    }

    private void editTotalBalance() {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.addView(fieldLabel("总余额（元）"));
        final EditText e = input("总余额（元）",
                trimNum(totalBalance(currentLedger())), true, false);
        e.setTextSize(20);
        form.addView(e, lp(ViewGroup.LayoutParams.MATCH_PARENT, dp(56)));
        form.addView(spacer(8));
        TextView note = text("每次记账自动从总余额里扣 / 加，不用管是哪个账户出的钱。"
                + "手动改这里会覆盖当前总余额；之后修改任意一个账户余额，"
                + "总余额会重新按三个账户之和对齐。", 13, false, secondary());
        note.setLineSpacing(dp(3), 1f);
        form.addView(note);
        showGlassDialog("修改总余额", form, "保存", accent(), d -> {
            try {
                currentLedger().put("totalBalance",
                        parseMoney(e.getText().toString()));
                saveLocal(true);
                refresh();
                if (currentPage == 1) showPage(1);
                d.dismiss();
            } catch (Exception ex) { toast("金额格式不正确"); }
        }, null, null, "取消");
    }

    private String trimNum(double v) {
        if (v == Math.floor(v)) return String.valueOf((long) v);
        return String.valueOf(v);
    }

    private double parseMoney(String s) {
        s = s.trim().replace(",", "").replace("¥", "");
        if (s.isEmpty()) return 0;
        return Double.parseDouble(s);
    }

    private void showVehicleDialog(final JSONObject existing) {
        // Snapshot for 总余额 delta: editing adjusts the pool by the
        // change in cash effect, never re-deducts the whole record.
        final JSONObject existingSnapshot;
        try {
            existingSnapshot = existing == null ? null
                    : new JSONObject(existing.toString());
        } catch (Exception e) { throw new RuntimeException(e); }
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        String today = new SimpleDateFormat("yyyy-MM-dd", Locale.CHINA).format(new Date());
        final int[] typeSel = {existing == null ? 0
                : isLoan(existing) ? 1 : isReceivable(existing) ? 2 : 0};
        final EditText date = input("日期 YYYY-MM-DD", existing == null ? today : existing.optString("date", today), false, false);
        final EditText name = input("车辆名", existing == null ? "" : existing.optString("name", ""), false, false);
        final EditText purchase = input("购买价格（元）", existing == null ? "" : trimNum(existing.optDouble("purchase", 0)), true, false);
        final EditText refurb = input("整备支出（元）",
                existing == null ? ""
                        : isReceivable(existing)
                                ? (hasCost(existing)
                                        ? trimNum(existing.optDouble("cost", 0)) : "")
                                : trimNum(existing.optDouble("refurb", 0)),
                true, false);
        final EditText debtor = input("欠款人（如：小宇）",
                existing == null ? "" : existing.optString("debtor", ""),
                false, false);
        final EditText sale = input("售出价格（元，未售出留空）",
                existing != null && hasSale(existing)
                        ? trimNum(existing.optDouble("sale", 0)) : "", true, false);
        date.setFocusable(false);
        date.setClickable(true);
        date.setOnClickListener(v -> {
            Calendar cal = Calendar.getInstance();
            try {
                String[] parts = date.getText().toString().trim().split("-");
                cal.set(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]) - 1, Integer.parseInt(parts[2]));
            } catch (Exception ignored) { }
            new DatePickerDialog(this, android.R.style.Theme_Material_Dialog_Alert, (picker, y, m, d) ->
                    date.setText(String.format(Locale.CHINA, "%04d-%02d-%02d", y, m + 1, d)),
                    cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show();
        });

        // 分类 selector: 车辆 / 借款 / 应收, iOS segmented pill with sliding thumb
        form.addView(fieldLabel("分类"));
        FrameLayout typeSeg = new FrameLayout(this);
        typeSeg.setBackground(glass(999));
        final View typeThumb = new View(this);
        typeThumb.setBackground(glassAccent(999));
        FrameLayout.LayoutParams typeThumbLp = new FrameLayout.LayoutParams(dp(80), dp(36));
        typeThumbLp.gravity = Gravity.START | Gravity.CENTER_VERTICAL;
        typeThumbLp.setMargins(dp(4), dp(4), 0, dp(4));
        typeSeg.addView(typeThumb, typeThumbLp);
        LinearLayout typeRow = new LinearLayout(this);
        typeRow.setOrientation(LinearLayout.HORIZONTAL);
        typeRow.setPadding(dp(4), dp(4), dp(4), dp(4));
        final TextView[] typeBtns = new TextView[3];
        String[] typeLabels = {"车辆", "借款", "应收"};
        for (int i = 0; i < 3; i++) {
            TextView b = text(typeLabels[i], 14, true, secondary());
            b.setGravity(Gravity.CENTER);
            b.setMinHeight(dp(36));
            b.setBackground(rounded(Color.TRANSPARENT, 999));
            b.setClickable(true);
            typeBtns[i] = b;
            LinearLayout.LayoutParams tp = lp(0, dp(36));
            tp.weight = 1f;
            typeRow.addView(b, tp);
        }
        typeSeg.addView(typeRow, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        form.addView(typeSeg, lp(ViewGroup.LayoutParams.MATCH_PARENT, dp(44)));

        final TextView nameLabel = fieldLabel("车辆名");
        final TextView debtorLabel = fieldLabel("欠款人");
        final TextView purchaseLabel = fieldLabel("购买价格");
        final TextView refurbLabel = fieldLabel("整备支出");
        final TextView saleLabel = fieldLabel("售出价格（未售出留空）");
        form.addView(fieldLabel("日期（点按选择）")); form.addView(date, lp(ViewGroup.LayoutParams.MATCH_PARENT, dp(52)));
        form.addView(nameLabel); form.addView(name, lp(ViewGroup.LayoutParams.MATCH_PARENT, dp(52)));
        form.addView(debtorLabel); form.addView(debtor, lp(ViewGroup.LayoutParams.MATCH_PARENT, dp(52)));
        form.addView(purchaseLabel); form.addView(purchase, lp(ViewGroup.LayoutParams.MATCH_PARENT, dp(52)));
        form.addView(refurbLabel); form.addView(refurb, lp(ViewGroup.LayoutParams.MATCH_PARENT, dp(52)));
        form.addView(saleLabel); form.addView(sale, lp(ViewGroup.LayoutParams.MATCH_PARENT, dp(52)));

        final Runnable applyType = () -> {
            int type = typeSel[0];
            boolean loan = type == 1;
            boolean rec = type == 2;
            for (int i = 0; i < 3; i++)
                typeBtns[i].setTextColor(i == type ? onAccent() : secondary());
            int w = typeSeg.getWidth();
            if (w > 0) {
                int segW = (w - dp(8)) / 3;
                ViewGroup.LayoutParams tp = typeThumb.getLayoutParams();
                if (tp.width != segW) { tp.width = segW; typeThumb.setLayoutParams(tp); }
                typeThumb.animate().translationX(type * segW)
                        .setDuration(300).setInterpolator(EASE_OUT).start();
            }
            nameLabel.setText(loan ? "名称" : "车辆名");
            name.setHint(loan ? "名称（如：借给谁）" : "车辆名");
            debtorLabel.setVisibility(rec ? View.VISIBLE : View.GONE);
            debtor.setVisibility(rec ? View.VISIBLE : View.GONE);
            purchaseLabel.setText(rec ? "应收金额" : loan ? "借款金额" : "购买价格");
            purchase.setHint(rec ? "应收金额（元）"
                    : loan ? "借款金额（元）" : "购买价格（元）");
            refurbLabel.setText(rec ? "购买成本（选填，填了结清时算利润）" : "整备支出");
            refurb.setHint(rec ? "购买成本（元，选填）" : "整备支出（元）");
            refurbLabel.setVisibility(loan ? View.GONE : View.VISIBLE);
            refurb.setVisibility(loan ? View.GONE : View.VISIBLE);
            saleLabel.setText(rec ? "已收金额（没收到留空）"
                    : loan ? "已收回金额（未收回留空）" : "售出价格（未售出留空）");
            sale.setHint(rec ? "已收金额（元，没收到留空）"
                    : loan ? "已收回金额（元，未收回留空）" : "售出价格（元，未售出留空）");
        };
        for (int i = 0; i < 3; i++) {
            final int type = i;
            typeBtns[i].setOnClickListener(v -> { typeSel[0] = type; applyType.run(); });
        }
        typeSeg.post(applyType);

        ScrollView formScroll = new ScrollView(this);
        formScroll.setVerticalScrollBarEnabled(false);
        formScroll.addView(form);

        showGlassDialog(existing == null ? "新增记录" : "修改记录", formScroll, "保存", accent(), d -> {
            try {
                String nm = name.getText().toString().trim();
                if (nm.isEmpty()) { toast(typeSel[0] == 1 ? "请填写名称" : "请填写车辆名"); return; }
                JSONObject v = existing == null ? new JSONObject() : existing;
                if (!v.has("id")) v.put("id", UUID.randomUUID().toString());
                v.put("type", typeSel[0] == 1 ? "loan"
                        : typeSel[0] == 2 ? "receivable" : "car");
                v.put("date", date.getText().toString().trim());
                v.put("name", nm);
                if (typeSel[0] == 2) {
                    v.put("debtor", debtor.getText().toString().trim());
                    String costText = refurb.getText().toString().trim();
                    if (costText.isEmpty()) v.remove("cost");
                    else v.put("cost", parseMoney(costText));
                } else {
                    v.remove("debtor");
                    v.remove("cost");
                }
                v.put("purchase", parseMoney(purchase.getText().toString()));
                v.put("refurb", typeSel[0] == 0
                        ? parseMoney(refurb.getText().toString()) : 0);
                String saleText = sale.getText().toString().trim();
                if (saleText.isEmpty()) v.put("sale", JSONObject.NULL);
                else v.put("sale", parseMoney(saleText));
                if (existing == null) vehicles().put(v);
                adjustTotalBalance(round2(poolEffect(v)
                        - poolEffect(existingSnapshot)));
                saveLocal(true);
                refresh();
                toast("已保存到本机");
                d.dismiss();
            } catch (Exception ex) {
                toast("保存失败，请检查金额和日期格式");
            }
        }, existing != null ? "删除" : null,
                existing != null ? d -> { d.dismiss(); confirmDelete(existing); } : null,
                "取消", true);
    }

    private void confirmDelete(final JSONObject target) {
        TextView msg = text("确定删除「" + target.optString("name", "") + "」吗？此操作只影响本机数据，同步上传后云端也会更新。",
                15, false, secondary());
        msg.setLineSpacing(dp(4), 1f);
        showGlassDialog(isReceivable(target) ? "删除应收"
                : isLoan(target) ? "删除借款" : "删除车辆", msg, "删除", RED, d -> {
            JSONArray arr = vehicles();
            JSONArray next = new JSONArray();
            for (int i = 0; i < arr.length(); i++) {
                JSONObject v = arr.optJSONObject(i);
                if (v != null && v != target) next.put(v);
            }
            try { currentLedger().put("vehicles", next); } catch (Exception ignored) {}
            adjustTotalBalance(round2(-poolEffect(target)));
            saveLocal(true);
            d.dismiss();
            // iOS-style removal: the row fades and collapses while the
            // rows below slide up, then the list rebuilds from data.
            SwipeRow gone = null;
            for (SwipeRow sr : swipeRows)
                if (sr.vehicle == target) { gone = sr; break; }
            if (gone == null || gone.row.getParent() == null
                    || gone.row.getHeight() <= 0) {
                refresh();
                return;
            }
            if (openSwipeRow == gone) openSwipeRow = null;
            final View rowView = gone.row;
            final int startH = rowView.getHeight();
            final ViewGroup.MarginLayoutParams mlp =
                    (ViewGroup.MarginLayoutParams) rowView.getLayoutParams();
            final int startMargin = mlp.bottomMargin;
            ValueAnimator collapse = ValueAnimator.ofFloat(0f, 1f);
            collapse.setDuration(340);
            collapse.setInterpolator(EASE_IN_OUT);
            collapse.addUpdateListener(a -> {
                float t = (Float) a.getAnimatedValue();
                rowView.setAlpha(1f - t);
                rowView.setTranslationX(-dp(24) * t);
                mlp.height = Math.max(0, Math.round(startH * (1f - t)));
                mlp.bottomMargin = Math.round(startMargin * (1f - t));
                rowView.setLayoutParams(mlp);
            });
            collapse.addListener(new android.animation.AnimatorListenerAdapter() {
                private boolean done = false;
                @Override public void onAnimationEnd(android.animation.Animator animation) {
                    if (!done) { done = true; refresh(); }
                }
                @Override public void onAnimationCancel(android.animation.Animator animation) {
                    if (!done) { done = true; refresh(); }
                }
            });
            collapse.start();
        }, null, null, "取消");
    }

    private void confirmDialog(String title, String message, String primaryText, Runnable action) {
        TextView msg = text(message, 15, false, secondary());
        msg.setLineSpacing(dp(4), 1f);
        showGlassDialog(title, msg, primaryText, accent(), d -> { d.dismiss(); action.run(); },
                null, null, "取消");
    }

    // ---------- 对账差额 ----------
    private View reconcileRow(String label, String value, boolean boldValue, int valueColor) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(7), 0, dp(7));
        TextView l = text(label, 14, false, secondary());
        row.addView(l, lp(0, ViewGroup.LayoutParams.WRAP_CONTENT));
        ((LinearLayout.LayoutParams) l.getLayoutParams()).weight = 1f;
        TextView v = fitNumber(text(value, boldValue ? 17 : 15, boldValue, valueColor),
                boldValue ? 17 : 15, 11);
        v.setLayoutParams(lp(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        row.addView(v);
        return row;
    }


    /** Manual 实际收益 for hand checking: the user fills in what they
        actually made, and 差额 = 理论收益 − 实际收益 derives from it
        (live-previewed while typing, and recomputed whenever 理论收益
        changes). 恢复自动计算 clears the override and returns to the
        reconcile-derived value. Confirming a reconcile also clears it,
        so a stale manual figure never overrides a fresh 对账. */
    private void showManualActualDialog() {
        final JSONObject ledger = currentLedger();
        final double theory = round2(ledgerTotals(ledger)[3]);
        final Double manual = manualActualProfit(ledger);
        final double autoDiff = totalDifference(ledger);
        final boolean hasBaseline = ledger.optJSONObject("lastReconcile") != null;
        double prefill = manual != null ? manual
                : hasBaseline ? round2(theory - autoDiff) : theory;

        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        TextView intro = text("人工核对时，把实际赚到的钱填进来，"
                + "差额会按「理论收益 − 实际收益」自动算出。"
                + "之后卖车让理论收益变化时，差额也会跟着重算。",
                14, false, secondary());
        intro.setLineSpacing(dp(3), 1f);
        form.addView(intro);
        form.addView(spacer(10));
        form.addView(reconcileRow("理论收益（累计利润）", signedMoney(theory),
                false, theory < 0 ? RED : GREEN_DARK));
        form.addView(fieldLabel("实际收益（元，可填负数）"));
        final EditText amountInput = input("实际收益（元）",
                trimNum(round2(prefill)), true, false);
        amountInput.setTextSize(20);
        amountInput.setSelectAllOnFocus(true);
        form.addView(amountInput, lp(ViewGroup.LayoutParams.MATCH_PARENT, dp(56)));
        form.addView(spacer(6));
        final TextView preview = text("", 15, true, label());
        preview.setLineSpacing(dp(3), 1f);
        form.addView(preview);
        final Runnable updatePreview = () -> {
            String raw = amountInput.getText().toString().trim();
            if (raw.isEmpty() || raw.equals("-") || raw.equals("+")
                    || raw.equals(".") || raw.equals("-.")) {
                preview.setText("差额 = 理论收益 − 实际收益");
                preview.setTextColor(secondary());
                return;
            }
            try {
                double actual = parseMoney(raw);
                double diff = round2(theory - actual);
                preview.setText("差额 = " + signedMoney(theory) + " − "
                        + signedMoney(actual) + " = " + signedMoney(diff));
                preview.setTextColor(diff > 0 ? ORANGE : GREEN_DARK);
            } catch (Exception e) {
                preview.setText("金额格式不正确，请输入数字");
                preview.setTextColor(RED);
            }
        };
        amountInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence cs, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence cs, int a, int b, int c) { }
            @Override public void afterTextChanged(android.text.Editable e) {
                updatePreview.run();
            }
        });
        updatePreview.run();
        final Dialog[] holder = new Dialog[1];
        if (manual != null) {
            form.addView(spacer(8));
            TextView manualNote = text("当前实际收益为手动填写。"
                    + "点「恢复自动计算」后，改回按对账差额自动计算；"
                    + "确认一次对账也会自动恢复。",
                    13, false, tertiary());
            manualNote.setLineSpacing(dp(3), 1f);
            form.addView(manualNote);
            form.addView(spacer(12));
            Button restoreBtn = pillButton("恢复自动计算",
                    Color.argb(48, 255, 255, 255), label(), v -> {
                        ledger.remove("manualActualProfit");
                        saveLocal(true);
                        refresh();
                        if (holder[0] != null) holder[0].dismiss();
                        toast("已恢复自动计算实际收益");
                    });
            form.addView(restoreBtn,
                    lp(ViewGroup.LayoutParams.MATCH_PARENT, dp(50)));
        }

        holder[0] = showGlassDialog("填写实际收益", form, "保存", accent(), d -> {
            String raw = amountInput.getText().toString().trim();
            if (raw.isEmpty()) {
                toast("请填写实际收益金额");
                return;
            }
            try {
                double actual = round2(parseMoney(raw));
                if (Double.isNaN(actual) || Double.isInfinite(actual))
                    throw new NumberFormatException("not finite");
                ledger.put("manualActualProfit", actual);
                saveLocal(true);
                refresh();
                d.dismiss();
                toast("已保存实际收益，差额 "
                        + signedMoney(round2(theory - actual)));
            } catch (Exception e) {
                toast("金额格式不正确，请输入数字");
            }
        }, null, null, "取消", true);
        amountInput.post(() -> {
            amountInput.requestFocus();
            android.view.inputmethod.InputMethodManager imm =
                    (android.view.inputmethod.InputMethodManager)
                            getSystemService(INPUT_METHOD_SERVICE);
            if (imm != null)
                imm.showSoftInput(amountInput,
                        android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT);
        });
    }

    /** Reconcile: 差额 = 上次总计 + 期间利润 − 当前总计.
        Buying a car deducts 总余额 and adds vehicle amount (total
        unchanged); selling adds the sale price back to 总余额. Whatever
        the profit cannot explain is the period difference. */
    private void showReconcileDialog() {
        final JSONObject ledger = currentLedger();
        double[] totals = ledgerTotals(ledger);
        final double balanceTotal = round2(totals[0]);
        final double vehicleAmount = round2(totals[1]);
        final double currentTotal = round2(totals[2]);
        final double cumulativeProfit = round2(totals[3]);
        final JSONObject rec = ledger.optJSONObject("lastReconcile");

        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        final boolean hasManualActual = manualActualProfit(ledger) != null;
        TextView intro = text("请先把微信 / 支付宝 / 银行卡余额改成实际数字"
                + "（总余额会自动对齐），车辆买卖也都录完，再确认对账。"
                + (hasManualActual
                        ? "确认对账后，手动填写的实际收益会被清除，"
                                + "改回按对账差额自动计算。"
                        : ""), 14, false, secondary());
        intro.setLineSpacing(dp(3), 1f);
        form.addView(intro);
        form.addView(spacer(10));
        form.addView(reconcileRow("当前总计", money(currentTotal), true, label()));
        form.addView(reconcileRow("总余额", money(balanceTotal), false, secondary()));
        form.addView(reconcileRow("车辆金额（在售＋应收）", money(vehicleAmount), false, secondary()));
        double loanAmount = round2(currentTotal - balanceTotal - vehicleAmount);
        if (loanAmount > 0)
            form.addView(reconcileRow("借款（未收）", money(loanAmount), false, secondary()));

        final EditText noteInput;
        final double difference;
        if (rec == null) {
            difference = 0;
            form.addView(spacer(10));
            TextView first = text("这是第一次对账：只把当前总计设为对账起点，"
                    + "不记差额。之后每次对账，期间利润解释不了的部分"
                    + "会自动记为差额。", 14, false, secondary());
            first.setLineSpacing(dp(3), 1f);
            form.addView(first);
            noteInput = null;
        } else {
            double lastTotal = round2(rec.optDouble("total", 0));
            double periodProfit = round2(cumulativeProfit
                    - rec.optDouble("cumulativeProfit", 0));
            difference = round2(lastTotal + periodProfit - currentTotal);
            form.addView(spacer(6));
            form.addView(hairline());
            form.addView(reconcileRow("上次对账（" + rec.optString("date", "—") + "）总计",
                    money(lastTotal), false, secondary()));
            form.addView(reconcileRow("期间利润", signedMoney(periodProfit),
                    false, periodProfit < 0 ? RED : GREEN_DARK));
            form.addView(reconcileRow("当前总计", money(currentTotal), false, secondary()));
            form.addView(hairline());
            String resultLabel = difference > 0 ? "期间差额"
                    : difference < 0 ? "期间差额（为负）" : "期间差额";
            form.addView(reconcileRow(resultLabel,
                    difference == 0 ? money(0) : signedMoney(difference), true,
                    difference > 0 ? ORANGE : GREEN_DARK));
            TextView formula = text("差额 = 上次总计 + 期间利润 − 当前总计。"
                    + (difference < 0
                            ? "差额为负，说明这段时间总计涨得比利润还多。"
                            : "买车只是把总余额变成车辆金额，不会产生差额。"),
                    13, false, tertiary());
            formula.setLineSpacing(dp(3), 1f);
            form.addView(formula);
            form.addView(fieldLabel("备注（可留空）"));
            noteInput = input("备注", "", false, false);
            form.addView(noteInput, lp(ViewGroup.LayoutParams.MATCH_PARENT, dp(50)));
        }

        ScrollView formScroll = new ScrollView(this);
        formScroll.setVerticalScrollBarEnabled(false);
        formScroll.addView(form);

        showGlassDialog("对账", formScroll,
                rec == null ? "设为对账起点" : "确认对账", accent(), d -> {
            try {
                if (rec != null && Math.abs(difference) >= 0.005) {
                    JSONObject entry = new JSONObject();
                    entry.put("id", UUID.randomUUID().toString());
                    entry.put("date", todayStr());
                    entry.put("amount", difference);
                    String note = noteInput == null ? ""
                            : noteInput.getText().toString().trim();
                    entry.put("note", note.isEmpty() ? "对账差额" : note);
                    livingEntries(ledger).put(entry);
                }
                JSONObject baseline = new JSONObject();
                baseline.put("date", todayStr());
                baseline.put("total", currentTotal);
                baseline.put("cumulativeProfit", cumulativeProfit);
                ledger.put("lastReconcile", baseline);
                // Fresh reconcile takes over from any manual 实际收益.
                ledger.remove("manualActualProfit");
                saveLocal(true);
                refresh();
                d.dismiss();
                if (rec == null) toast("已设对账起点：" + money(currentTotal));
                else if (Math.abs(difference) < 0.005) toast("对账完成：没有差额");
                else toast("对账完成：差额 " + signedMoney(difference));
            } catch (Exception e) {
                toast("对账失败：" + e.getMessage());
            }
        }, null, null, "取消", true);
    }

    private void showLivingHistoryDialog() {
        final JSONObject ledger = currentLedger();
        JSONArray arr = livingEntries(ledger);
        List<JSONObject> entries = new ArrayList<>();
        for (int i = 0; i < arr.length(); i++) {
            JSONObject e = arr.optJSONObject(i);
            if (e != null) entries.add(e);
        }
        Collections.sort(entries, (a, b) ->
                b.optString("date", "").compareTo(a.optString("date", "")));

        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        TextView intro = text("每次对账记下的差额（正数是钱出去了，负数是钱多出来了）。"
                + "删除只删这条记录，不改变对账起点，下次对账不会重复计入。",
                13, false, secondary());
        intro.setLineSpacing(dp(3), 1f);
        form.addView(intro);
        form.addView(spacer(10));
        if (entries.isEmpty()) {
            TextView empty = text("暂无差额记录。点「对账」开始第一次对账。",
                    15, false, secondary());
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(0, dp(24), 0, dp(24));
            form.addView(empty);
        }
        final Dialog[] holder = new Dialog[1];
        for (final JSONObject entry : entries) {
            double amount = entry.optDouble("amount", 0);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(14), dp(12), dp(8), dp(12));
            row.setBackground(rounded(Color.argb(40, 255, 255, 255), 18));
            LinearLayout texts = new LinearLayout(this);
            texts.setOrientation(LinearLayout.VERTICAL);
            texts.addView(text(entry.optString("date", "—") + " · 差额"
                    + (amount < 0 ? "（为负）" : ""), 15, true, label()));
            String note = entry.optString("note", "");
            if (!note.isEmpty()) {
                texts.addView(spacer(3));
                texts.addView(text(note, 13, false, secondary()));
            }
            row.addView(texts, lp(0, ViewGroup.LayoutParams.WRAP_CONTENT));
            ((LinearLayout.LayoutParams) texts.getLayoutParams()).weight = 1f;
            TextView amt = fitNumber(text(signedMoney(amount), 16, true,
                    amount > 0 ? ORANGE : GREEN_DARK), 16, 11);
            amt.setLayoutParams(lp(ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
            row.addView(amt);
            TextView del = text("✕", 15, true, Color.rgb(255, 120, 120));
            del.setGravity(Gravity.CENTER);
            del.setBackground(ripple(rounded(Color.argb(40, 255, 80, 80), 999)));
            del.setContentDescription("删除这条差额记录");
            del.setClickable(true);
            del.setOnClickListener(v -> confirmDialog("删除差额记录",
                    "确定删除 " + entry.optString("date", "")
                            + " 的差额 " + signedMoney(amount)
                            + " 吗？对账起点不变，下次对账不会重复计入。",
                    "删除", () -> {
                        JSONArray next = new JSONArray();
                        JSONArray all = livingEntries(ledger);
                        for (int i = 0; i < all.length(); i++) {
                            JSONObject e = all.optJSONObject(i);
                            if (e != null && !e.optString("id", "")
                                    .equals(entry.optString("id", "")))
                                next.put(e);
                        }
                        try { ledger.put("livingEntries", next); }
                        catch (Exception ignored) { }
                        saveLocal(true);
                        refresh();
                        if (holder[0] != null) holder[0].dismiss();
                        showLivingHistoryDialog();
                    }));
            pressFeedback(del);
            row.addView(del, lpMargins(dp(38), dp(38), 8, 0, 0, 0));
            form.addView(row, lpMargins(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 8));
        }
        ScrollView formScroll = new ScrollView(this);
        formScroll.setVerticalScrollBarEnabled(false);
        formScroll.addView(form);
        holder[0] = showGlassDialog("差额记录", formScroll, null, accent(),
                null, null, null, "关闭", true);
    }

    // ---------- GitHub sync (unchanged behavior) ----------
    private void saveSettings() {
        if (ownerInput == null || repoInput == null || tokenInput == null) return;
        prefs.edit()
                .putString("owner", ownerInput.getText().toString().trim())
                .putString("repo", repoInput.getText().toString().trim())
                .putString("token", tokenInput.getText().toString().trim())
                .apply();
    }

    private void setStatus(String s) {
        main.post(() -> {
            if (statusView != null) statusView.setText(s);
            if (drawerAccountSub != null) drawerAccountSub.setText(accountSubtitle());
            prefs.edit().putString("status", s).apply();
            if (s.contains("同步成功")) toast("✓ " + s);
            else if (s.contains("失败") || s.contains("无效") || s.contains("权限不足")) toast(s);
        });
    }

    private String accountSubtitle() {
        String owner = prefs.getString("owner", "");
        String repo = prefs.getString("repo", "vehicle-ledger-data");
        return owner + " / " + repo + " · 私有仓库";
    }

    private String ownerVal() {
        return ownerInput != null ? ownerInput.getText().toString().trim()
                : prefs.getString("owner", "");
    }
    private String repoVal() {
        return repoInput != null ? repoInput.getText().toString().trim()
                : prefs.getString("repo", "vehicle-ledger-data");
    }
    private String tokenVal() {
        return tokenInput != null ? tokenInput.getText().toString().trim()
                : prefs.getString("token", "");
    }

    private boolean checkSettings() {
        saveSettings();
        if (ownerVal().isEmpty() || repoVal().isEmpty() || tokenVal().isEmpty()) {
            toast("请先填写 GitHub 用户名、仓库名和令牌");
            if (currentPage != 1) showPage(1);
            return false;
        }
        return true;
    }

    private static class HttpResult {
        int code; String body;
        HttpResult(int c, String b) { code = c; body = b; }
    }

    private HttpResult http(String method, String url, String jsonBody) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setRequestMethod(method);
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(20000);
        conn.setRequestProperty("Accept", "application/vnd.github+json");
        conn.setRequestProperty("Authorization", "Bearer " + tokenVal());
        conn.setRequestProperty("X-GitHub-Api-Version", "2022-11-28");
        conn.setRequestProperty("User-Agent", "vehicle-ledger-android");
        if (jsonBody != null) {
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            try (OutputStream out = conn.getOutputStream()) {
                out.write(jsonBody.getBytes(StandardCharsets.UTF_8));
            }
        }
        int code = conn.getResponseCode();
        InputStream in = code >= 400 ? conn.getErrorStream() : conn.getInputStream();
        StringBuilder sb = new StringBuilder();
        if (in != null) {
            try (BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
                String line;
                while ((line = r.readLine()) != null) sb.append(line);
            }
        }
        conn.disconnect();
        return new HttpResult(code, sb.toString());
    }

    private String contentsUrl() {
        return "https://api.github.com/repos/" + ownerVal() + "/" + repoVal()
                + "/contents/data.json";
    }

    private String friendlyError(int code, String body) {
        if (code == 401) return "令牌无效或已过期，请重新创建 Fine-grained PAT 后再试。";
        if (code == 403) return "权限不足：请确认令牌只授权该私有仓库且 Contents 权限为 Read and write。";
        if (code == 404) return "找不到仓库或文件：请确认私有仓库已创建、仓库名正确，且令牌已授权该仓库。";
        if (code == 409 || code == 422) return "云端数据已被其他设备更新，请先下载同步，再重新上传。";
        return "GitHub 返回错误 " + code + "：" + body;
    }


    // ---------- auto sync ----------
    private boolean syncConfigured() {
        if (ownerInput != null) saveSettings();
        return !prefs.getString("owner", "").trim().isEmpty()
                && !prefs.getString("repo", "").trim().isEmpty()
                && !prefs.getString("token", "").trim().isEmpty();
    }

    private void setSyncStatusQuiet(String s) {
        main.post(() -> {
            if (statusView != null) statusView.setText(s);
            prefs.edit().putString("status", s).apply();
        });
    }

    private String syncTimeText() {
        return new SimpleDateFormat("HH:mm", Locale.CHINA).format(new Date());
    }

    private void markSynced(long updatedAt) {
        autoSyncRetryStep = 0;
        prefs.edit().putBoolean("pendingSync", false)
                .putLong("lastSyncedUpdatedAt", updatedAt)
                .putLong("lastSyncAt", System.currentTimeMillis()).apply();
        setSyncStatusQuiet("已同步 " + syncTimeText());
    }

    private void scheduleAutoUpload() {
        if (!autoSyncEnabled || prefs == null) return;
        if (autoUploadRunnable != null) main.removeCallbacks(autoUploadRunnable);
        autoUploadRunnable = () -> {
            if (autoSyncEnabled && syncConfigured()
                    && prefs.getBoolean("pendingSync", false))
                uploadInternal(false, true);
        };
        main.postDelayed(autoUploadRunnable, 3000);
    }

    private void scheduleAutoRetry() {
        if (!autoSyncEnabled) return;
        long[] delays = {30000, 60000, 120000, 300000};
        long delay = delays[Math.min(autoSyncRetryStep, delays.length - 1)];
        autoSyncRetryStep++;
        if (autoRetryRunnable != null) main.removeCallbacks(autoRetryRunnable);
        autoRetryRunnable = () -> {
            if (autoSyncEnabled && syncConfigured()
                    && prefs.getBoolean("pendingSync", false))
                uploadInternal(false, true);
        };
        main.postDelayed(autoRetryRunnable, delay);
    }

    private void autoSyncOnResume() {
        if (!autoSyncEnabled || prefs == null || data == null) return;
        long now = System.currentTimeMillis();
        if (now - lastAutoCheckAt < 45000) return;
        lastAutoCheckAt = now;
        if (!syncConfigured()) return;
        if (prefs.getBoolean("pendingSync", false)) {
            // Upload path itself checks remote-newer before writing.
            main.postDelayed(() -> {
                if (autoSyncEnabled && prefs.getBoolean("pendingSync", false))
                    uploadInternal(false, true);
            }, 800);
        } else {
            autoCheckRemote();
        }
    }

    private void autoCheckRemote() {
        if (autoSyncInFlight) return;
        autoSyncInFlight = true;
        syncExecutor.execute(() -> {
            try {
                HttpResult r = http("GET", contentsUrl(), null);
                if (r.code == 404) {
                    // No cloud copy yet: create it from local data.
                    autoSyncInFlight = false;
                    if (data.optLong("updatedAt", 0) > 0) uploadInternal(false, true);
                    return;
                }
                if (r.code != 200) return;
                JSONObject resp = new JSONObject(r.body);
                String b64 = resp.optString("content", "").replace("\n", "").replace("\r", "");
                final JSONObject remote = normalize(new JSONObject(
                        new String(Base64.decode(b64, Base64.DEFAULT), StandardCharsets.UTF_8)));
                long remoteAt = remote.optLong("updatedAt", 0);
                long localAt = data.optLong("updatedAt", 0);
                long baseline = prefs.getLong("lastSyncedUpdatedAt", 0);
                if (remoteAt == localAt) {
                    markSynced(localAt);
                } else if (remoteAt > localAt) {
                    if (baseline == 0 && localAt > 0 && totalVehicleCount() > 0) {
                        // First auto-sync with differing copies: ask, don't guess.
                        promptSyncConflict(remote);
                    } else if (!prefs.getBoolean("pendingSync", false)) {
                        applyRemote(remote);
                    } else {
                        promptSyncConflict(remote);
                    }
                } else {
                    // Local newer (e.g. edits from before auto-sync existed).
                    autoSyncInFlight = false;
                    uploadInternal(false, true);
                    return;
                }
            } catch (Exception ignored) {
                // Offline etc.: stay quiet, next resume/change retries.
            } finally {
                autoSyncInFlight = false;
            }
        });
    }

    private void promptSyncConflict(final JSONObject remote) {
        main.post(() -> {
            if (conflictPromptShowing || isFinishing()) return;
            conflictPromptShowing = true;
            TextView msg = text("云端和本机都有更新，自动同步已暂停。请选择保留哪一份，另一份将被覆盖。",
                    15, false, secondary());
            msg.setLineSpacing(dp(4), 1f);
            showGlassDialog("同步冲突", msg, "用云端覆盖本机", accent(),
                    d -> { d.dismiss(); conflictPromptShowing = false; applyRemote(remote); },
                    "用本机覆盖云端", d -> { d.dismiss(); conflictPromptShowing = false; uploadInternal(true, true); },
                    "稍后处理");
            // If dismissed via 稍后， allow prompting again next check.
            main.postDelayed(() -> conflictPromptShowing = false, 60000);
        });
        setSyncStatusQuiet("同步冲突：等待选择保留哪一份");
    }

    private void download(final boolean force) {
        if (!checkSettings()) return;
        setStatus("⏳ 正在从 GitHub 下载…");
        syncExecutor.execute(() -> {
            try {
                HttpResult r = http("GET", contentsUrl(), null);
                if (r.code == 404) {
                    setStatus("云端还没有 data.json。先点「上传同步」创建云端数据。");
                    return;
                }
                if (r.code != 200) { setStatus(friendlyError(r.code, r.body)); return; }
                JSONObject resp = new JSONObject(r.body);
                String b64 = resp.optString("content", "").replace("\n", "").replace("\r", "");
                String json = new String(Base64.decode(b64, Base64.DEFAULT), StandardCharsets.UTF_8);
                final JSONObject remote = normalize(new JSONObject(json));
                long remoteAt = remote.optLong("updatedAt", 0);
                long localAt = data.optLong("updatedAt", 0);
                if (!force && localAt > remoteAt && totalVehicleCount() > 0) {
                    main.post(() -> confirmDialog("本机数据更新",
                            "本机数据比云端更新，下载会覆盖本机账目。确定继续吗？",
                            "覆盖本机", () -> applyRemote(remote)));
                    setStatus("已取消下载：本机数据比云端更新。");
                    return;
                }
                applyRemote(remote);
            } catch (Exception e) {
                setStatus("下载失败：" + e.getMessage() + "。请检查网络后重试。");
            }
        });
    }

    private void applyRemote(JSONObject remote) {
        data = remote;
        suppressAutoSync = true;
        saveLocal(false);
        suppressAutoSync = false;
        markSynced(remote.optLong("updatedAt", 0));
        main.post(() -> {
            refresh();
            if (currentPage == 3) showPage(3);
        });
        setSyncStatusQuiet("已同步 " + syncTimeText());
    }

    private void upload(final boolean force) {
        if (!checkSettings()) return;
        uploadInternal(force, false);
    }

    private void uploadInternal(final boolean force, final boolean auto) {
        if (auto && autoSyncInFlight) { scheduleAutoUpload(); return; }
        if (auto) autoSyncInFlight = true;
        if (auto) setSyncStatusQuiet("同步中…");
        else setStatus("⏳ 正在上传到 GitHub…");
        syncExecutor.execute(() -> {
            try {
                String sha = null;
                HttpResult get = http("GET", contentsUrl(), null);
                if (get.code == 200) {
                    JSONObject resp = new JSONObject(get.body);
                    sha = resp.optString("sha", null);
                    String b64 = resp.optString("content", "").replace("\n", "").replace("\r", "");
                    try {
                        JSONObject remote = normalize(new JSONObject(
                                new String(Base64.decode(b64, Base64.DEFAULT), StandardCharsets.UTF_8)));
                        long remoteAt = remote.optLong("updatedAt", 0);
                        long localAt = data.optLong("updatedAt", 0);
                        if (!force && remoteAt > localAt) {
                            if (auto) {
                                promptSyncConflict(remote);
                            } else {
                                main.post(() -> confirmDialog("云端数据更新",
                                        "云端数据比本机更新，上传会覆盖云端账目。建议先下载。确定仍要上传吗？",
                                        "覆盖云端", () -> upload(true)));
                                setStatus("已暂停上传：云端数据比本机更新。");
                            }
                            return;
                        }
                    } catch (Exception ignored) {
                        // Remote file exists but is not our JSON; sha still lets us replace it.
                    }
                } else if (get.code != 404) {
                    if (auto) { setSyncStatusQuiet("同步失败，点按重试"); scheduleAutoRetry(); }
                    else setStatus(friendlyError(get.code, get.body));
                    return;
                }
                JSONObject body = new JSONObject();
                body.put("message", "Sync vehicle ledger " + nowText());
                body.put("content", Base64.encodeToString(
                        data.toString(2).getBytes(StandardCharsets.UTF_8), Base64.NO_WRAP));
                if (sha != null && !sha.isEmpty()) body.put("sha", sha);
                final long uploadedAt = data.optLong("updatedAt", 0);
                HttpResult put = http("PUT", contentsUrl(), body.toString());
                if (put.code == 200 || put.code == 201) {
                    // Only clear pending if nothing changed during upload.
                    if (data.optLong("updatedAt", 0) == uploadedAt) {
                        markSynced(uploadedAt);
                    } else {
                        scheduleAutoUpload();
                    }
                    if (!auto) setStatus("上传同步成功：" + nowText());
                } else if (auto) {
                    setSyncStatusQuiet("同步失败，点按重试");
                    scheduleAutoRetry();
                } else {
                    setStatus(friendlyError(put.code, put.body));
                }
            } catch (Exception e) {
                if (auto) {
                    setSyncStatusQuiet("同步失败，点按重试");
                    scheduleAutoRetry();
                } else {
                    setStatus("上传失败：" + e.getMessage() + "。数据已保存在本机，联网后可重试。");
                }
            } finally {
                if (auto) autoSyncInFlight = false;
            }
        });
    }

    private String nowText() {
        return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.CHINA).format(new Date());
    }

    private void toast(String s) {
        main.post(() -> Toast.makeText(this, s, Toast.LENGTH_LONG).show());
    }

    @Override
    protected void onDestroy() {
        if (drawerAnimator != null) drawerAnimator.cancel();
        if (pageAnimator != null) pageAnimator.cancel();
        if (searchAnimator != null) searchAnimator.cancel();
        for (SwipeRow sr : swipeRows)
            if (sr.animator != null) sr.animator.cancel();
        main.removeCallbacksAndMessages(null);
        if (velocityTracker != null) { velocityTracker.recycle(); velocityTracker = null; }
        super.onDestroy();
    }

    // ---------- Side drawer ----------
    @Override
    public void onBackPressed() {
        if (lockOverlay != null) { /* locked: ignore back */ }
        else if (splashOverlay != null) dismissSplash(true);
        else if (drawerOpen) closeDrawer(true);
        else if (currentPage != 0) showPage(0);
        else super.onBackPressed();
    }

    // ---------- dock: full bar <-> + circle morph ----------
    private void setDockHidden(boolean hidden, boolean animate) {
        if (hidden == dockHidden && animate) return;
        dockHidden = hidden;
        updateDock(animate);
    }

    private void setDockCompact(boolean compact, boolean animate) {
        if (compact == dockCompact) return;
        dockCompact = compact;
        updateDock(animate);
    }

    private void updateDock(boolean animate) {
        if (dockBar == null || fabPlus == null) return;
        boolean showFull = !dockHidden && !dockCompact && currentPage == 0;
        boolean showFab = !dockHidden && dockCompact && currentPage == 0;
        dockBar.animate().cancel();
        fabPlus.animate().cancel();
        if (!animate) {
            dockBar.setVisibility(showFull ? View.VISIBLE : View.GONE);
            dockBar.setAlpha(1f); dockBar.setTranslationX(0f);
            dockBar.setScaleX(1f); dockBar.setScaleY(1f);
            fabPlus.setVisibility(showFab ? View.VISIBLE : View.GONE);
            fabPlus.setAlpha(showFab ? 1f : 0f);
            fabPlus.setScaleX(1f); fabPlus.setScaleY(1f);
            return;
        }
        // Full dock: shrink toward right edge + fade when morphing away
        if (showFull) {
            dockBar.setVisibility(View.VISIBLE);
            dockBar.setPivotX(dockBar.getWidth());
            dockBar.setPivotY(dockBar.getHeight() / 2f);
            dockBar.animate().alpha(1f).translationX(0f).scaleX(1f).scaleY(1f)
                    .setDuration(360)
                    .setInterpolator(EASE_OUT).start();
        } else if (dockBar.getVisibility() == View.VISIBLE) {
            dockBar.setPivotX(dockBar.getWidth());
            dockBar.setPivotY(dockBar.getHeight() / 2f);
            dockBar.animate().alpha(0f).scaleX(0.55f).scaleY(0.82f)
                    .translationX(dp(30)).setDuration(300)
                    .setInterpolator(EASE_IN_OUT)
                    .withEndAction(() -> {
                        if (dockHidden || dockCompact || currentPage != 0)
                            dockBar.setVisibility(View.GONE);
                    }).start();
        }
        // + circle: pop in at bottom-right / shrink out
        if (showFab) {
            fabPlus.setVisibility(View.VISIBLE);
            fabPlus.setScaleX(0.5f); fabPlus.setScaleY(0.5f);
            fabPlus.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(360)
                    .setInterpolator(new android.view.animation.OvershootInterpolator(1.15f)).start();
        } else if (fabPlus.getVisibility() == View.VISIBLE) {
            fabPlus.animate().alpha(0f).scaleX(0.5f).scaleY(0.5f).setDuration(260).setInterpolator(EASE_IN_OUT)
                    .withEndAction(() -> {
                        if (dockHidden || !dockCompact || currentPage != 0)
                            fabPlus.setVisibility(View.GONE);
                    }).start();
        }
    }

    // ---------- interactive drawer drag: follows the finger ----------
    private int drawerWidthPx() {
        if (drawerWidthCachedPx > 0) return drawerWidthCachedPx;
        if (drawerPanel != null && drawerPanel.getWidth() > 0)
            drawerWidthCachedPx = drawerPanel.getWidth();
        else
            drawerWidthCachedPx = Math.min(dp(360),
                    Math.round(getResources().getDisplayMetrics().widthPixels * 0.80f));
        return drawerWidthCachedPx;
    }

    /** Transforming the whole main UI (44 cards) + drawer every frame
        re-rasterises everything unless both live on hardware layers
        for the duration of the drag/animation. Layers are dropped when
        the drawer settles shut so normal scrolling pays nothing. */
    private void setDrawerLayers(boolean on) {
        // Hardware layers while drawer OR page transition is moving;
        // dropped when everything settles so scrolling pays nothing.
        boolean pageMoving = pageDragging
                || (pageProgress > 0f && pageProgress < 1f);
        int mainType = (on || pageMoving)
                ? View.LAYER_TYPE_HARDWARE : View.LAYER_TYPE_NONE;
        if (mainWrap != null && mainWrap.getLayerType() != mainType)
            mainWrap.setLayerType(mainType, null);
        if (mainFrameShadow != null && mainFrameShadow.getLayerType() != mainType)
            mainFrameShadow.setLayerType(mainType, null);
        if (pageContainer != null && pageContainer.getLayerType() != mainType)
            pageContainer.setLayerType(mainType, null);
        int type = on ? View.LAYER_TYPE_HARDWARE : View.LAYER_TYPE_NONE;
        if (drawerPanel != null && drawerPanel.getLayerType() != type)
            drawerPanel.setLayerType(type, null);
    }

    /** One composed transform for home: drawer slides it right with
        rounded frame corners; a sub-page pushing in parallaxes it
        slightly left and dims it the same iOS way. Both can run
        together (drawer menu -> sub-page) without fighting over
        translation/scale.
        NO vertical shrink: scaleY stays 1 so the main frame's top
        and bottom edges stay flush with the screen while the drawer
        is open. The old uniform 0.94 scale left a blank strip above
        and below the frame — most visible as an empty void in the
        bottom-right corner under the peek. A whisper of horizontal
        scale (1.5%) keeps a hint of depth without distorting text
        or opening any gap; the rounded left corners reveal only
        small triangles of the drawer-colored backdrop. */
    private void applyMainTransform() {
        float frameP = Math.max(drawerProgress, pageProgress * 0.85f);
        float tx = drawerWidthPx() * drawerProgress - dp(36) * pageProgress;
        float scaleX = 1f - 0.015f * drawerProgress - 0.01f * pageProgress;
        if (mainWrap != null) {
            mainWrap.setTranslationX(tx);
            mainWrap.setScaleX(scaleX);
            mainWrap.setScaleY(1f);
            mainWrap.setFrameProgress(frameP);
            // Fully covered by the opaque full-screen sub-page:
            // stop drawing home underneath it.
            mainWrap.setVisibility(pageProgress >= 0.999f
                    ? View.INVISIBLE : View.VISIBLE);
        }
        if (mainFrameShadow != null) {
            mainFrameShadow.setTranslationX(tx);
            mainFrameShadow.setScaleX(scaleX);
            mainFrameShadow.setScaleY(1f);
            mainFrameShadow.setFrameProgress(frameP);
        }
        if (drawerBackdrop != null) {
            // Backdrop fills whatever the scaled main frame reveals
            // (drawer shrink AND sub-page parallax shrink), in the
            // drawer panel color — bottom strip included, no white.
            float bp = Math.max(drawerProgress, pageProgress);
            if ((drawerBackdrop.getVisibility() == View.VISIBLE) != (bp > 0f))
                drawerBackdrop.setVisibility(bp > 0f
                        ? View.VISIBLE : View.GONE);
            drawerBackdrop.setAlpha(bp);
        }
        if (mainScrim != null) {
            float dim = Math.max(drawerProgress, pageProgress);
            if ((mainScrim.getVisibility() == View.VISIBLE) != (dim > 0f))
                mainScrim.setVisibility(dim > 0f ? View.VISIBLE : View.GONE);
            mainScrim.setAlpha(dim);
            mainScrim.setClickable(drawerProgress > 0f);
        }
    }

    /** Sub-page push/pop progress: 0 = home, 1 = page fully entered.
        Page slides in from the right; home parallaxes via
        applyMainTransform. Used by enter/exit animations AND the
        interactive left-edge back swipe (follow-finger). */
    private void applyPageProgress(float progress) {
        pageProgress = Math.max(0f, Math.min(1f, progress));
        if (pageWidthPx <= 0)
            pageWidthPx = getResources().getDisplayMetrics().widthPixels;
        if (pageContainer != null) {
            if ((pageContainer.getVisibility() == View.VISIBLE) != (pageProgress > 0f))
                pageContainer.setVisibility(pageProgress > 0f ? View.VISIBLE : View.GONE);
            pageContainer.setTranslationX(pageWidthPx * (1f - pageProgress));
            pageContainer.setPageProgress(pageProgress);
        }
        if (pageProgress > 0f && pageProgress < 1f) setDrawerLayers(true);
        applyMainTransform();
        if ((pageProgress <= 0f || pageProgress >= 1f) && !pageDragging
                && drawerProgress <= 0f)
            setDrawerLayers(false);
    }

    private void animatePageTo(final float target, long duration,
                               final Runnable onEnd) {
        if (pageAnimator != null) pageAnimator.cancel();
        final float from = pageProgress;
        pageAnimator = ValueAnimator.ofFloat(from, target);
        pageAnimator.setDuration(Math.max(120, duration));
        pageAnimator.setInterpolator(EASE_OUT);
        pageAnimator.addUpdateListener(a ->
                applyPageProgress((Float) a.getAnimatedValue()));
        final ValueAnimator anim = pageAnimator;
        final boolean[] cancelled = {false};
        pageAnimator.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationCancel(android.animation.Animator animation) {
                // Grabbed mid-flight by edge swipe: do not run the
                // completion action (e.g. finishExitPage) on cancel.
                cancelled[0] = true;
            }
            @Override public void onAnimationEnd(android.animation.Animator animation) {
                if (pageAnimator == anim) pageAnimator = null;
                if (!cancelled[0] && onEnd != null) onEnd.run();
            }
        });
        pageAnimator.start();
    }

    /** Exit animation finished: page is off-screen, back to home. */
    private void finishExitPage() {
        pageExiting = false;
        currentPage = 0;
        if (pageContainer != null) {
            pageContainer.setVisibility(View.GONE);
            pageContainer.removeAllViews();
            pageContainer.setTranslationX(0f);
        }
        applyPageProgress(0f);
        setDockHidden(false, true);
        refresh();
    }

    private void applyDrawerProgress(float progress) {
        drawerProgress = Math.max(0f, Math.min(1f, progress));
        int w = drawerWidthPx();
        boolean showing = drawerProgress > 0f;
        if (showing) setDrawerLayers(true);
        if (drawerOverlay != null
                && (drawerOverlay.getVisibility() == View.VISIBLE) != showing) {
            drawerOverlay.setVisibility(showing ? View.VISIBLE : View.GONE);
        }
        if (drawerPanel != null) drawerPanel.setTranslationX(-w * (1f - drawerProgress));
        if (drawerEdgeShadow != null) {
            drawerEdgeShadow.setTranslationX(-w * (1f - drawerProgress));
            drawerEdgeShadow.setAlpha(drawerProgress);
        }
        if (drawerEdgeLine != null) {
            drawerEdgeLine.setTranslationX(-w * (1f - drawerProgress));
            drawerEdgeLine.setAlpha(drawerProgress);
        }
        // Main interface (incl. hamburger) slides right together with
        // drawer; frame corners round off in proportion to progress
        // (0 -> 30dp) with faint hairline + soft shadow, composed
        // with any page parallax in applyMainTransform.
        applyMainTransform();
        if (!showing && !drawerDragging) setDrawerLayers(false);
    }

    private void animateDrawerTo(final float target, long duration) {
        if (drawerAnimator != null) drawerAnimator.cancel();
        final float from = drawerProgress;
        drawerAnimator = ValueAnimator.ofFloat(from, target);
        drawerAnimator.setDuration(Math.max(120, duration));
        drawerAnimator.setInterpolator(EASE_OUT);
        drawerAnimator.addUpdateListener(a -> applyDrawerProgress((Float) a.getAnimatedValue()));
        final ValueAnimator anim = drawerAnimator;
        drawerAnimator.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator animation) {
                if (drawerAnimator == anim) drawerAnimator = null;
                if (drawerProgress <= 0f && !drawerDragging) setDrawerLayers(false);
            }
        });
        drawerAnimator.start();
    }

    private float currentVelocityX(MotionEvent ev) {
        if (velocityTracker == null) return 0f;
        velocityTracker.addMovement(ev);
        velocityTracker.computeCurrentVelocity(1000);
        return velocityTracker.getXVelocity();
    }

    private void beginTabSwipe(MotionEvent ev) {
        tabSwipeDragging = true;
        if (openSwipeRow != null) closeSwipeRow(true);
        MotionEvent cancel = MotionEvent.obtain(ev);
        cancel.setAction(MotionEvent.ACTION_CANCEL);
        super.dispatchTouchEvent(cancel);
        cancel.recycle();
        if (homeScroll != null)
            homeScroll.requestDisallowInterceptTouchEvent(true);
    }

    private void applyTabDrag(float dx) {
        boolean atEdge = (filterIndex == 0 && dx > 0)
                || (filterIndex == 4 && dx < 0);
        float damped = dx * (atEdge ? 0.16f : 0.42f);
        if (listBox != null) {
            listBox.animate().cancel();
            listBox.setTranslationX(damped);
            listBox.setAlpha(1f - Math.min(0.25f,
                    Math.abs(damped) / Math.max(1, dp(320))));
        }
    }

    private void finishTabSwipe(MotionEvent ev, int action) {
        float velocity = currentVelocityX(ev);
        float dx = ev.getX() - touchDownX;
        tabSwipeDragging = false;
        tabSwipeCandidate = false;
        dragCandidate = false;
        downSwipeRow = null;
        if (velocityTracker != null) { velocityTracker.recycle(); velocityTracker = null; }
        if (action == MotionEvent.ACTION_CANCEL) {
            if (listBox != null) listBox.animate().translationX(0f).alpha(1f)
                    .setDuration(200).setInterpolator(EASE_OUT).start();
        } else if (dx < -dp(40) || velocity < -dp(360)) {
            switchFilterTab(1);
        } else if (dx > dp(40) || velocity > dp(360)) {
            switchFilterTab(-1);
        } else if (listBox != null) {
            listBox.animate().translationX(0f).alpha(1f)
                    .setDuration(220).setInterpolator(EASE_OUT).start();
        }
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        int action = ev.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            touchDownX = ev.getX(); touchDownY = ev.getY();
            touchDownTime = ev.getEventTime();
            drawerDragging = false;
            draggingSwipeRow = null;
            swallowTap = false;
            downSwipeRow = (currentPage == 0 && !drawerOpen) ? swipeRowAt(ev) : null;
            swipeStartReveal = downSwipeRow != null
                    ? downSwipeRow.reveal : 0f;
            if (openSwipeRow != null && downSwipeRow != openSwipeRow) {
                // Tap elsewhere closes the stretched delete segment (iOS style)
                closeSwipeRow(true);
                swallowTap = true;
            }
            // Candidate: ANY horizontal swipe on home. Edge-only failed on
            // real devices (system back gesture eats the left edge), so do
            // not restrict start X; horizontal-intent check below protects
            // taps and vertical scrolling.
            // Tab swipe works anywhere on the segmented bar or list,
            // including starting on a vehicle card. Card left-swipe is
            // disambiguated in MOVE (short/slow = delete reveal,
            // long/fast = next tab); card right-swipe = previous tab.
            // Drawer keeps only the left-edge zone (plus header area
            // outside the list, and closing an open drawer).
            tabSwipeCandidate = currentPage == 0 && !drawerOpen
                    && !tabSwipeAnimating
                    && (viewContainsRaw(segContainer, ev)
                        || viewContainsRaw(listBox, ev));
            tabSwipeDragging = false;
            gestureVerticalLocked = false;
            downRowWasOpen = downSwipeRow != null
                    && openSwipeRow == downSwipeRow
                    && downSwipeRow.reveal > dp(4);
            dragCandidate = currentPage == 0 && !touchInSearch(ev)
                    && (!tabSwipeCandidate || drawerOpen
                        || touchDownX <= dp(28));
            dragStartProgress = drawerProgress;
            // iOS edge-swipe back: sub-pages only, generous left-edge
            // zone. Home keeps its anywhere right-swipe drawer instead.
            pageDragCandidate = currentPage != 0
                    && touchDownX >= sidebarWidthPx
                    && touchDownX <= sidebarWidthPx + dp(40);
            pageDragging = false;
            dragStartPageProgress = pageProgress;
            if (velocityTracker != null) velocityTracker.recycle();
            velocityTracker = VelocityTracker.obtain();
            velocityTracker.addMovement(ev);
        } else if (action == MotionEvent.ACTION_MOVE) {
            if (velocityTracker != null) velocityTracker.addMovement(ev);
            float dx = ev.getX() - touchDownX;
            float dy = ev.getY() - touchDownY;
            if (swallowTap) return true;
            // Direction lock: once a gesture is clearly vertical and no
            // horizontal mode has started, it stays a scroll.
            if (!gestureVerticalLocked && !tabSwipeDragging
                    && draggingSwipeRow == null && !drawerDragging
                    && !pageDragging
                    && Math.abs(dy) > touchSlopPx
                    && Math.abs(dy) > Math.abs(dx) * 1.3f) {
                gestureVerticalLocked = true;
                tabSwipeCandidate = false;
                dragCandidate = false;
            }
            if (gestureVerticalLocked) return super.dispatchTouchEvent(ev);
            // Edge-swipe back on sub-pages: page follows the finger
            // right, home parallaxes back in underneath. Horizontal
            // intent check protects vertical scroll and taps.
            if (pageDragCandidate && !pageDragging
                    && dx > touchSlopPx && dx > Math.abs(dy) * 1.15f) {
                pageDragging = true;
                pageExiting = false;
                if (pageAnimator != null) pageAnimator.cancel();
                setDrawerLayers(true);
                MotionEvent cancel = MotionEvent.obtain(ev);
                cancel.setAction(MotionEvent.ACTION_CANCEL);
                super.dispatchTouchEvent(cancel);
                cancel.recycle();
            }
            if (pageDragging) {
                if (pageWidthPx <= 0)
                    pageWidthPx = getResources().getDisplayMetrics().widthPixels;
                applyPageProgress(dragStartPageProgress - dx / pageWidthPx);
                return true;
            }
            // Vehicle row swipe: left stretches 删除 out of the row's
            // right edge; right on an open row shrinks it back.
            // Checked before drawer so left-swipe never opens drawer, while
            // right-swipe on a closed row still opens the drawer below.
            if (downSwipeRow != null && !drawerDragging && currentPage == 0 && !drawerOpen) {
                boolean rowIntent = Math.abs(dx) > touchSlopPx
                        && Math.abs(dx) > Math.abs(dy) * 1.15f
                        && (dx < 0 || openSwipeRow == downSwipeRow
                            || swipeStartReveal > 0f);
                if (draggingSwipeRow == null && rowIntent) {
                    draggingSwipeRow = downSwipeRow;
                    // Grabbing a row mid-spring: stop the spring where it
                    // is and hand control straight to the finger.
                    if (draggingSwipeRow.animator != null) {
                        draggingSwipeRow.animator.cancel();
                        draggingSwipeRow.animator = null;
                    }
                    draggingSwipeRow.row.animate().cancel();
                    draggingSwipeRow.row.setAlpha(1f);
                    // reveal = base - dx, anchored at the grab point.
                    swipeStartReveal = draggingSwipeRow.reveal + dx;
                    if (openSwipeRow != null && openSwipeRow != draggingSwipeRow)
                        closeSwipeRow(true);
                    MotionEvent cancel = MotionEvent.obtain(ev);
                    cancel.setAction(MotionEvent.ACTION_CANCEL);
                    super.dispatchTouchEvent(cancel);
                    cancel.recycle();
                    if (homeScroll != null)
                        homeScroll.requestDisallowInterceptTouchEvent(true);
                }
                if (draggingSwipeRow != null) {
                    // Delete has priority on cards: only a deliberate
                    // very long left swipe (over 55% of screen width,
                    // at least 220dp) converts to next tab. Normal
                    // swipe-delete, even overshooting the reveal width,
                    // never switches category. An already-open delete
                    // row never converts.
                    float tabConvertPx = Math.max(dp(220),
                            getResources().getDisplayMetrics().widthPixels * 0.55f);
                    if (!downRowWasOpen && dx < -tabConvertPx
                            && tabSwipeCandidate) {
                        animateSwipeRow(draggingSwipeRow, 0f, true);
                        draggingSwipeRow = null;
                        downSwipeRow = null;
                        beginTabSwipe(ev);
                        applyTabDrag(dx);
                        return true;
                    }
                    float reveal = swipeStartReveal - dx;
                    float cap = swipeDeleteWidth();
                    if (reveal > cap) {
                        float excess = reveal - cap;
                        reveal = cap + swipeRubberMax()
                                * (1f - (float) Math.exp(-excess / dp(64)));
                    } else if (reveal < 0f) {
                        reveal = -dp(6) * (1f - (float) Math.exp(reveal / dp(64)));
                    }
                    applySwipeReveal(draggingSwipeRow, reveal);
                    return true;
                }
            }
            // Tab swipe: segmented bar / summary / cards / list gaps.
            // Right swipe starting in the left-edge zone belongs to
            // the drawer instead.
            if (tabSwipeCandidate && currentPage == 0 && !drawerOpen) {
                if (!tabSwipeDragging
                        && Math.abs(dx) > touchSlopPx
                        && Math.abs(dx) > Math.abs(dy) * 1.15f
                        && !(dx > 0 && touchDownX <= dp(28))) {
                    beginTabSwipe(ev);
                }
                if (tabSwipeDragging) {
                    applyTabDrag(dx);
                    return true;
                }
            }
            if (dragCandidate && !drawerDragging
                    && Math.abs(dx) > touchSlopPx && Math.abs(dx) > Math.abs(dy) * 1.15f
                    && (drawerOpen || drawerProgress > 0f || dx > 0)) {
                drawerDragging = true;
                setDrawerLayers(true);
                if (drawerAnimator != null) drawerAnimator.cancel();
                // Cancel press/click/scroll in children
                MotionEvent cancel = MotionEvent.obtain(ev);
                cancel.setAction(MotionEvent.ACTION_CANCEL);
                super.dispatchTouchEvent(cancel);
                cancel.recycle();
                if (!drawerOpen) { drawerOpen = true; setDockHidden(true, true); }
            }
            if (drawerDragging) {
                applyDrawerProgress(dragStartProgress + dx / drawerWidthPx());
                return true;
            }
        } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            pageDragCandidate = false;
            if (pageDragging) {
                float velocity = 0f;
                if (velocityTracker != null) {
                    velocityTracker.addMovement(ev);
                    velocityTracker.computeCurrentVelocity(1000);
                    velocity = velocityTracker.getXVelocity();
                }
                pageDragging = false;
                // Fling right or drag past ~38% exits to home; a short
                // partial swipe springs back to the settled page.
                boolean exit = action != MotionEvent.ACTION_CANCEL
                        && (velocity > dp(420)
                            || (velocity >= -dp(420) && pageProgress < 0.62f));
                if (exit) {
                    pageExiting = true;
                    animatePageTo(0f, 300, this::finishExitPage);
                } else {
                    animatePageTo(1f, 340, null);
                }
                if (velocityTracker != null) { velocityTracker.recycle(); velocityTracker = null; }
                return true;
            }
            if (swallowTap) {
                swallowTap = false;
                dragCandidate = false;
                downSwipeRow = null;
                if (velocityTracker != null) { velocityTracker.recycle(); velocityTracker = null; }
                return true;
            }
            if (tabSwipeDragging) {
                finishTabSwipe(ev, action);
                return true;
            }
            tabSwipeCandidate = false;
            gestureVerticalLocked = false;
            if (draggingSwipeRow != null) {
                float velocity = currentVelocityX(ev);
                float upDx = ev.getX() - touchDownX;
                // Only a deliberate long fast fling left on a closed
                // card = next tab; ordinary delete flings stay delete.
                if (action != MotionEvent.ACTION_CANCEL && !downRowWasOpen
                        && velocity < -dp(1100) && upDx < -dp(180)
                        && filterIndex < 4) {
                    animateSwipeRow(draggingSwipeRow, 0f, true);
                    draggingSwipeRow = null;
                    downSwipeRow = null;
                    dragCandidate = false;
                    if (velocityTracker != null) { velocityTracker.recycle(); velocityTracker = null; }
                    switchFilterTab(1);
                    return true;
                }
                float reveal = draggingSwipeRow.reveal;
                boolean open = action != MotionEvent.ACTION_CANCEL
                        && (velocity < -dp(420)
                            || (velocity <= dp(420)
                                && reveal > swipeDeleteWidth() / 2f));
                // Hand the fling velocity to the spring so the snap
                // continues the finger's motion instead of restarting.
                animateSwipeRow(draggingSwipeRow,
                        open ? swipeDeleteWidth() : 0f, true,
                        action == MotionEvent.ACTION_CANCEL ? 0f : velocity);
                draggingSwipeRow = null;
                downSwipeRow = null;
                dragCandidate = false;
                if (velocityTracker != null) { velocityTracker.recycle(); velocityTracker = null; }
                return true;
            }
            downSwipeRow = null;
            if (drawerDragging) {
                float velocity = 0f;
                if (velocityTracker != null) {
                    velocityTracker.addMovement(ev);
                    velocityTracker.computeCurrentVelocity(1000);
                    velocity = velocityTracker.getXVelocity();
                }
                boolean open;
                if (velocity > dp(420)) open = true;
                else if (velocity < -dp(420)) open = false;
                else open = drawerProgress > 0.45f;
                drawerDragging = false;
                dragCandidate = false;
                if (open) {
                    drawerOpen = true;
                    setDockHidden(true, true);
                    animateDrawerTo(1f, 240);
                } else {
                    drawerOpen = false;
                    animateDrawerTo(0f, 240);
                    if (currentPage == 0) setDockHidden(false, true);
                    onDrawerClosed();
                }
                if (velocityTracker != null) { velocityTracker.recycle(); velocityTracker = null; }
                return true;
            }
            dragCandidate = false;
            if (velocityTracker != null) { velocityTracker.recycle(); velocityTracker = null; }
        }
        return super.dispatchTouchEvent(ev);
    }

    private boolean touchInSearch(MotionEvent ev) {
        if (searchBar == null || searchCompact) return false;
        if (searchInput == null || !searchInput.isFocused()) return false;
        searchBar.getLocationOnScreen(tmpLoc);
        float x = ev.getRawX(), y = ev.getRawY();
        return x >= tmpLoc[0] && x <= tmpLoc[0] + searchBar.getWidth()
                && y >= tmpLoc[1] && y <= tmpLoc[1] + searchBar.getHeight();
    }

    private void updateSearchCircleStyle() {
        if (searchBar == null) return;
        // Accent-tinted glass circle signals an active filter while compact.
        // Called per keystroke: only swap the drawable when state changes.
        String key = themeIndex + "|" + searchCompact + "|" + searchQuery.isEmpty();
        if (key.equals(lastSearchCircleStyleKey)) return;
        lastSearchCircleStyleKey = key;
        boolean active = searchCompact && !searchQuery.isEmpty();
        searchBar.setBackground(active ? glassAccent(999) : glass(999));
        if (searchCircle != null)
            searchCircle.setIconColor(active ? onAccent() : label());
    }

    /** Apply one morph progress value: 0 = expanded pill, 1 = circle.
        Width, content fade and icon pop are all pure functions of this
        single value, so reversing direction at any point is seamless —
        there are no parallel animators to fight or get stuck. The inner
        expanded row keeps a FIXED expanded width (right-anchored and
        clipped by the shrinking pill), so the EditText never relayouts
        per frame; only the cheap FrameLayout header re-measures. */
    private void applySearchProgress(float p) {
        searchProgress = Math.max(0f, Math.min(1f, p));
        if (searchBar == null || headerBar == null) return;
        int headerW = headerBar.getWidth();
        if (headerW <= 0) return;
        final int expandedW = tabletMode ? headerW : headerW - dp(52);
        final int collapsedW = dp(42);
        FrameLayout.LayoutParams lp =
                (FrameLayout.LayoutParams) searchBar.getLayoutParams();
        int w = Math.round(expandedW + (collapsedW - expandedW) * searchProgress);
        int newW = searchProgress <= 0f
                ? ViewGroup.LayoutParams.MATCH_PARENT : w;
        if (lp.width != newW) {
            lp.width = newW;
            searchBar.setLayoutParams(lp);
        }
        // Expanded content: fixed width, anchored to the right edge so it
        // is clipped away as the pill shrinks toward the circle.
        FrameLayout.LayoutParams elp =
                (FrameLayout.LayoutParams) searchExpanded.getLayoutParams();
        if (elp.width != expandedW || elp.gravity != (Gravity.END | Gravity.CENTER_VERTICAL)) {
            elp.width = expandedW;
            elp.gravity = Gravity.END | Gravity.CENTER_VERTICAL;
            searchExpanded.setLayoutParams(elp);
        }
        float expandedAlpha = Math.max(0f, Math.min(1f, 1f - searchProgress * 2.4f));
        searchExpanded.setVisibility(expandedAlpha > 0f ? View.VISIBLE : View.GONE);
        searchExpanded.setAlpha(expandedAlpha);
        float circleT = Math.max(0f, Math.min(1f, (searchProgress - 0.35f) / 0.65f));
        searchCircle.setVisibility(circleT > 0f ? View.VISIBLE : View.GONE);
        searchCircle.setAlpha(circleT);
        float cs = 0.55f + 0.45f * circleT;
        searchCircle.setScaleX(cs);
        searchCircle.setScaleY(cs);
        // Only the settled circle takes taps; mid-morph touches fall
        // through to scrolling instead of queueing another reversal.
        searchCircle.setClickable(searchProgress > 0.9f);
    }

    /** Morph search pill <-> search-icon circle, same silky style as dock <-> + .
        Single-animator state machine: every call retargets from the
        CURRENT progress with duration proportional to the remaining
        distance, and a generation counter makes end/cancel callbacks
        from superseded animations no-ops. Rapid up/down scrolling can
        therefore never freeze the pill half-expanded. */
    private void setSearchCompact(boolean compact, boolean animate) {
        if (searchBar == null || headerBar == null) return;
        if (compact && searchInput != null && searchInput.isFocused()) return;
        float target = compact ? 1f : 0f;
        if (compact == searchCompact
                && (searchAnimator != null || searchProgress == target)) return;
        if (headerBar.getWidth() <= 0) {
            headerBar.post(() -> setSearchCompact(compact, animate));
            return;
        }
        searchCompact = compact;
        if (compact && searchInput != null) searchInput.clearFocus();
        // Kill any legacy property animators; progress drives everything.
        searchExpanded.animate().cancel();
        searchCircle.animate().cancel();
        final int gen = ++searchAnimGen;
        if (searchAnimator != null) {
            ValueAnimator old = searchAnimator;
            searchAnimator = null;
            old.cancel(); // its callbacks see a stale gen and do nothing
        }
        updateSearchCircleStyle();
        if (!animate || searchProgress == target) {
            applySearchProgress(target);
            searchBar.setLayerType(View.LAYER_TYPE_NONE, null);
            return;
        }
        searchBar.setLayerType(View.LAYER_TYPE_HARDWARE, null);
        final float from = searchProgress;
        ValueAnimator anim = ValueAnimator.ofFloat(from, target);
        anim.setDuration(Math.max(90L, Math.round(340f * Math.abs(target - from))));
        anim.setInterpolator(EASE_OUT);
        anim.addUpdateListener(a -> {
            if (gen == searchAnimGen)
                applySearchProgress((Float) a.getAnimatedValue());
        });
        anim.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator animation) {
                if (gen != searchAnimGen) return; // superseded: stay silent
                searchAnimator = null;
                applySearchProgress(target);
                searchBar.setLayerType(View.LAYER_TYPE_NONE, null);
            }
            @Override public void onAnimationCancel(android.animation.Animator animation) {
                if (gen != searchAnimGen) return;
                searchAnimator = null;
                searchBar.setLayerType(View.LAYER_TYPE_NONE, null);
            }
        });
        searchAnimator = anim;
        anim.start();
    }

    private void onDrawerClosed() {
        if (ownerInput != null) saveSettings();
        if (drawerAccountName != null)
            drawerAccountName.setText(prefs.getString("owner", ""));
        if (drawerAccountSub != null) drawerAccountSub.setText(accountSubtitle());
    }

    // ---------- dedicated pages (sync / settings) ----------
    private void showPage(int page) {
        if (ownerInput != null && page != currentPage) saveSettings();
        if (drawerOpen) closeDrawer(true);
        if (page == 0) {
            if (currentPage == 0 || pageProgress <= 0f) {
                // Already home: nothing to pop.
                currentPage = 0;
                setDockHidden(false, true);
                refresh();
                return;
            }
            // Pop: page slides right revealing home (parallax back),
            // same animation as the interactive edge swipe / back tap.
            if (pageExiting) return;
            pageExiting = true;
            setDrawerLayers(true);
            animatePageTo(0f, 340, this::finishExitPage);
            return;
        }
        boolean entering = currentPage == 0;
        boolean samePage = page == currentPage && pageProgress >= 0.999f;
        // 主题色 starts collapsed each time 设置 is entered; an in-place
        // rebuild (theme pick) keeps whatever state it was in.
        if (page == 2 && currentPage != 2) themeExpanded = false;
        currentPage = page;
        pageExiting = false;
        // Home stays visible underneath for parallax; it stops drawing
        // once the opaque page fully covers it (applyMainTransform).
        setDockHidden(true, entering);
        pageContainer.removeAllViews();
        pageContainer.setVisibility(View.VISIBLE);
        ScrollView scroll = new ScrollView(this);
        pageScroll = scroll;
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(tabletMode ? 28 : 20), dp(52), dp(tabletMode ? 28 : 20), dp(48));
        scroll.addView(root);
        pageContainer.addView(scroll, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        TextView back = text("‹", 30, true, label());
        back.setGravity(Gravity.CENTER);
        back.setBackground(ripple(glass(18)));
        back.setContentDescription("返回");
        back.setClickable(true);
        back.setOnClickListener(v -> showPage(0));
        pressFeedback(back);
        topBar.addView(back, lp(dp(52), dp(52)));
        root.addView(topBar);
        root.addView(spacer(18));
        root.addView(text(page == 1 ? "账户与同步" : page == 3 ? "多账本" : "设置",
                32, true, label()));
        root.addView(spacer(6));
        root.addView(text(page == 1 ? "余额、账户与 GitHub 私有仓库同步"
                        : page == 3 ? "每个账本有独立的车辆与微信 / 支付宝 / 银行卡余额"
                        : "主题色、Excel 导入导出与关于",
                15, false, secondary()));
        root.addView(spacer(22));

        if (page == 1) buildSyncPage(root);
        else if (page == 3) buildLedgersPage(root);
        else buildSettingsPage(root);

        if (samePage) {
            // In-place rebuild (rename/delete ledger, theme restore):
            // already settled full-screen, no transition.
            applyPageProgress(1f);
        } else if (entering) {
            // iOS push: page slides in from the right over home, home
            // parallaxes left + dims + rounds its frame corners.
            applyPageProgress(0f);
            setDrawerLayers(true);
            animatePageTo(1f, 380, null);
        } else {
            // Sub-page -> sub-page (drawer menu): short slide+fade of
            // the new content, page surface itself stays settled.
            applyPageProgress(1f);
            scroll.setTranslationX(dp(48));
            scroll.setAlpha(0f);
            scroll.setLayerType(View.LAYER_TYPE_HARDWARE, null);
            scroll.animate().translationX(0f).alpha(1f).setDuration(340)
                    .setInterpolator(EASE_OUT)
                    .withEndAction(() -> scroll.setLayerType(View.LAYER_TYPE_NONE, null))
                    .start();
        }
    }

    private LinearLayout pageCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(22), dp(20), dp(22), dp(22));
        cardify(card, 28);
        card.setLayoutParams(lpMargins(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 16));
        return card;
    }

    private void buildSyncPage(LinearLayout root) {
        // Balances card (merged 账户): tap a row to edit that balance.
        LinearLayout balCard = pageCard();
        balCard.addView(text("账户余额 · " + currentLedgerName(), 19, true, label()));
        balCard.addView(spacer(4));
        balCard.addView(text("点按任意一行修改余额；保存后总余额按三个账户重新对齐", 13, false, secondary()));
        String[][] balRows = {{"微信", "wechat"}, {"支付宝", "alipay"}, {"银行卡", "bank"}};
        int[] balDots = {Color.rgb(52, 199, 89), Color.rgb(90, 140, 255), Color.rgb(255, 159, 10)};
        for (int i = 0; i < balRows.length; i++) {
            final String balLabel = balRows[i][0];
            final String balKey = balRows[i][1];
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setMinimumHeight(dp(56));
            row.setPadding(dp(4), dp(6), dp(4), dp(6));
            row.setBackground(ripple(rounded(Color.TRANSPARENT, 16)));
            row.setClickable(true);
            row.setContentDescription("修改" + balLabel + "余额");
            row.setOnClickListener(v -> editBalance(balLabel, balKey));
            pressFeedback(row);
            View dot = new View(this);
            GradientDrawable dotBg = new GradientDrawable();
            dotBg.setShape(GradientDrawable.OVAL);
            dotBg.setColor(balDots[i]);
            dot.setBackground(dotBg);
            row.addView(dot, lpMargins(dp(10), dp(10), 0, 0, 12, 0));
            row.addView(text(balLabel, 16, true, label()));
            TextView amt = fitNumber(text(money(balances().optDouble(balKey, 0)), 16, true, label()), 16, 11);
            amt.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams amtLp = lp(0, ViewGroup.LayoutParams.WRAP_CONTENT);
            amtLp.weight = 1f;
            row.addView(amt, amtLp);
            TextView chev = text("›", 22, false, tertiary());
            chev.setGravity(Gravity.CENTER);
            row.addView(chev, lpMargins(dp(28), dp(40), 4, 0, 0, 0));
            balCard.addView(row);
        }
        balCard.addView(hairline());
        LinearLayout totalRow = new LinearLayout(this);
        totalRow.setOrientation(LinearLayout.HORIZONTAL);
        totalRow.setGravity(Gravity.CENTER_VERTICAL);
        totalRow.setMinimumHeight(dp(56));
        totalRow.setPadding(dp(4), dp(6), dp(4), dp(6));
        totalRow.setBackground(ripple(rounded(Color.TRANSPARENT, 16)));
        totalRow.setClickable(true);
        totalRow.setContentDescription("修改总余额");
        totalRow.setOnClickListener(v -> editTotalBalance());
        pressFeedback(totalRow);
        LinearLayout totalTexts = new LinearLayout(this);
        totalTexts.setOrientation(LinearLayout.VERTICAL);
        totalTexts.addView(text("总余额", 16, true, label()));
        totalTexts.addView(text("记账自动从这里扣 / 加", 12, false, secondary()));
        totalRow.addView(totalTexts, lp(0, ViewGroup.LayoutParams.WRAP_CONTENT));
        ((LinearLayout.LayoutParams) totalTexts.getLayoutParams()).weight = 1f;
        TextView totalAmt = fitNumber(text(money(totalBalance(currentLedger())), 16, true, label()), 16, 11);
        totalAmt.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        totalRow.addView(totalAmt, lp(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        TextView totalChev = text("›", 22, false, tertiary());
        totalChev.setGravity(Gravity.CENTER);
        totalRow.addView(totalChev, lpMargins(dp(28), dp(40), 4, 0, 0, 0));
        balCard.addView(totalRow);
        root.addView(balCard);

        LinearLayout account = pageCard();
        account.addView(text("GitHub 账户", 19, true, label()));
        account.addView(spacer(6));
        TextView desc = text("数据保存在私有仓库的 data.json，令牌只存放在本机。", 13, false, secondary());
        desc.setLineSpacing(dp(3), 1f);
        account.addView(desc);
        account.addView(fieldLabel("GitHub 用户名"));
        ownerInput = input("GitHub 用户名", prefs.getString("owner", ""), false, false);
        account.addView(ownerInput, lp(ViewGroup.LayoutParams.MATCH_PARENT, dp(52)));
        account.addView(fieldLabel("私有仓库名"));
        repoInput = input("私有仓库名", prefs.getString("repo", "vehicle-ledger-data"), false, false);
        account.addView(repoInput, lp(ViewGroup.LayoutParams.MATCH_PARENT, dp(52)));
        account.addView(fieldLabel("访问令牌（Fine-grained PAT）"));
        tokenInput = input("github_pat_…", prefs.getString("token", ""), false, true);
        account.addView(tokenInput, lp(ViewGroup.LayoutParams.MATCH_PARENT, dp(52)));
        root.addView(account);

        LinearLayout sync = pageCard();
        sync.addView(text("GitHub 同步", 19, true, label()));
        sync.addView(spacer(8));
        // 自动同步 toggle row
        LinearLayout autoRow = new LinearLayout(this);
        autoRow.setOrientation(LinearLayout.HORIZONTAL);
        autoRow.setGravity(Gravity.CENTER_VERTICAL);
        autoRow.setMinimumHeight(dp(56));
        LinearLayout autoTitle = new LinearLayout(this);
        autoTitle.setOrientation(LinearLayout.VERTICAL);
        autoTitle.addView(text("自动同步", 16, true, label()));
        autoTitle.addView(text("改完自动上传，打开自动检查云端", 12, false, secondary()));
        autoRow.addView(autoTitle, lp(0, ViewGroup.LayoutParams.WRAP_CONTENT));
        ((LinearLayout.LayoutParams) autoTitle.getLayoutParams()).weight = 1f;
        final TextView autoToggle = text(autoSyncEnabled ? "开" : "关", 14, true,
                autoSyncEnabled ? onAccent() : secondary());
        autoToggle.setGravity(Gravity.CENTER);
        autoToggle.setBackground(rounded(autoSyncEnabled ? accent()
                : Color.argb(48, 255, 255, 255), 20));
        autoToggle.setContentDescription("自动同步开关");
        autoRow.addView(autoToggle, lp(dp(64), dp(40)));
        autoRow.setClickable(true);
        autoRow.setOnClickListener(v -> {
            saveSettings();
            autoSyncEnabled = !autoSyncEnabled;
            prefs.edit().putBoolean("autoSync", autoSyncEnabled).apply();
            autoToggle.setText(autoSyncEnabled ? "开" : "关");
            autoToggle.setTextColor(autoSyncEnabled ? onAccent() : secondary());
            autoToggle.setBackground(rounded(autoSyncEnabled ? accent()
                    : Color.argb(48, 255, 255, 255), 20));
            toast(autoSyncEnabled ? "自动同步已开启" : "自动同步已关闭");
            if (autoSyncEnabled) {
                lastAutoCheckAt = 0;
                autoSyncOnResume();
            }
        });
        sync.addView(autoRow);
        sync.addView(spacer(12));
        Button up = pillButton("上传同步", accent(), onAccent(), v -> upload(false));
        sync.addView(up, lp(ViewGroup.LayoutParams.MATCH_PARENT, dp(54)));
        sync.addView(spacer(10));
        Button down = pillButton("下载同步", Color.argb(56, 255, 255, 255), label(), v -> download(false));
        sync.addView(down, lp(ViewGroup.LayoutParams.MATCH_PARENT, dp(54)));
        sync.addView(spacer(14));
        statusView = text(prefs.getString("status", "尚未同步"), 13, false, secondary());
        statusView.setLineSpacing(dp(3), 1f);
        statusView.setOnClickListener(v -> {
            if (syncConfigured()) {
                lastAutoCheckAt = 0;
                if (prefs.getBoolean("pendingSync", false)) uploadInternal(false, true);
                else autoCheckRemote();
            }
        });
        sync.addView(statusView);
        root.addView(sync);
    }

    private void buildSettingsPage(LinearLayout root) {
        // ---- 主题色: collapsed row, tap to expand the color list ----
        LinearLayout themes = pageCard();
        LinearLayout themeHeader = new LinearLayout(this);
        themeHeader.setOrientation(LinearLayout.HORIZONTAL);
        themeHeader.setGravity(Gravity.CENTER_VERTICAL);
        themeHeader.setMinimumHeight(dp(56));
        themeHeader.setPadding(dp(4), dp(4), dp(4), dp(4));
        themeHeader.setBackground(ripple(rounded(Color.TRANSPARENT, 16)));
        themeHeader.setClickable(true);
        themeHeader.setContentDescription("主题色，点按展开选择");
        pressFeedback(themeHeader);
        LinearLayout themeTitleBox = new LinearLayout(this);
        themeTitleBox.setOrientation(LinearLayout.VERTICAL);
        themeTitleBox.addView(text("主题色", 17, true, label()));
        themeTitleBox.addView(spacer(3));
        themeTitleBox.addView(text("点按展开选择颜色", 13, false, secondary()));
        themeHeader.addView(themeTitleBox, lp(0, ViewGroup.LayoutParams.WRAP_CONTENT));
        ((LinearLayout.LayoutParams) themeTitleBox.getLayoutParams()).weight = 1f;
        View currentSwatch = new View(this);
        GradientDrawable curBg = new GradientDrawable();
        curBg.setShape(GradientDrawable.OVAL);
        curBg.setColor(themeIndex >= 6 ? THEME_GRADIENT[themeIndex][0] : THEME_ACCENT[themeIndex]);
        curBg.setStroke(Math.max(1, dp(1) / 2), Color.argb(90, 255, 255, 255));
        currentSwatch.setBackground(curBg);
        themeHeader.addView(currentSwatch, lpMargins(dp(26), dp(26), 0, 0, 10, 0));
        themeHeader.addView(text(THEME_NAMES[themeIndex], 15, false, secondary()));
        TextView chevron = text("›", 22, false, tertiary());
        chevron.setGravity(Gravity.CENTER);
        chevron.setRotation(themeExpanded ? 90f : 0f);
        themeHeader.addView(chevron, lpMargins(dp(28), dp(40), 6, 0, 0, 0));
        themes.addView(themeHeader);

        final LinearLayout themeList = new LinearLayout(this);
        themeList.setOrientation(LinearLayout.VERTICAL);
        themeList.addView(spacer(8));
        for (int i = 0; i < THEME_NAMES.length; i++) {
            final int idx = i;
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(12), dp(8), dp(12), dp(8));
            row.setMinimumHeight(dp(56));
            row.setBackground(ripple(rounded(
                    idx == themeIndex ? accentAlpha(26) : Color.TRANSPARENT, 16)));
            row.setClickable(true);
            row.setOnClickListener(v -> applyTheme(idx));
            pressFeedback(row);
            View swatch = new View(this);
            GradientDrawable swBg = new GradientDrawable();
            swBg.setShape(GradientDrawable.OVAL);
            swBg.setColor(idx >= 6 ? THEME_GRADIENT[idx][0] : THEME_ACCENT[idx]);
            swBg.setStroke(Math.max(1, dp(1) / 2), Color.argb(90, 255, 255, 255));
            swatch.setBackground(swBg);
            row.addView(swatch, lpMargins(dp(30), dp(30), 0, 0, 12, 0));
            TextView nm = text(THEME_NAMES[idx], 16, idx == themeIndex, label());
            row.addView(nm, lp(0, ViewGroup.LayoutParams.WRAP_CONTENT));
            ((LinearLayout.LayoutParams) nm.getLayoutParams()).weight = 1f;
            if (idx == themeIndex) row.addView(text("✓", 18, true, accent()));
            themeList.addView(row);
        }
        themeList.setVisibility(themeExpanded ? View.VISIBLE : View.GONE);
        themes.addView(themeList);
        themeHeader.setOnClickListener(v -> {
            themeExpanded = !themeExpanded;
            chevron.animate().rotation(themeExpanded ? 90f : 0f)
                    .setDuration(260).setInterpolator(EASE_OUT).start();
            animateExpand(themeList, themeExpanded);
        });
        root.addView(themes);

        // ---- 黑夜模式: 关闭 / 开启 / 自动（跟随系统） ----
        LinearLayout nightCard = pageCard();
        nightCard.addView(text("黑夜模式", 17, true, label()));
        nightCard.addView(spacer(4));
        nightCard.addView(text("自动将跟随系统深色模式开关", 13, false, secondary()));
        nightCard.addView(spacer(14));
        // Sliding-thumb segmented control, same silky motion as the
        // home filter: the thumb glides and label colours crossfade
        // BEFORE the page itself crossfades to the new appearance.
        nightSegContainer = new FrameLayout(this);
        nightSegContainer.setBackground(glass(999));
        nightSegThumb = new View(this);
        nightSegThumb.setBackground(glassAccent(999));
        FrameLayout.LayoutParams nightThumbLp =
                new FrameLayout.LayoutParams(dp(80), dp(40));
        nightThumbLp.gravity = Gravity.START | Gravity.CENTER_VERTICAL;
        nightThumbLp.setMargins(dp(4), dp(4), 0, dp(4));
        nightSegContainer.addView(nightSegThumb, nightThumbLp);
        LinearLayout nightSeg = new LinearLayout(this);
        nightSeg.setOrientation(LinearLayout.HORIZONTAL);
        nightSeg.setPadding(dp(4), dp(4), dp(4), dp(4));
        String[] nightLabels = {"关闭", "开启", "自动"};
        nightSegButtons = new TextView[3];
        for (int i = 0; i < 3; i++) {
            final int setting = i;
            boolean selected = nightModeSetting == i;
            TextView b = text(nightLabels[i], 15, true,
                    selected ? onAccent() : secondary());
            b.setGravity(Gravity.CENTER);
            b.setMinHeight(dp(40));
            b.setBackground(ripple(rounded(Color.TRANSPARENT, 999)));
            b.setClickable(true);
            b.setContentDescription("黑夜模式：" + nightLabels[i]);
            b.setOnClickListener(v -> animateNightSelection(setting));
            pressFeedback(b);
            nightSegButtons[i] = b;
            LinearLayout.LayoutParams sp = lp(0, dp(40));
            sp.weight = 1f;
            nightSeg.addView(b, sp);
        }
        nightSegContainer.addView(nightSeg, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        nightCard.addView(nightSegContainer,
                lp(ViewGroup.LayoutParams.MATCH_PARENT, dp(48)));
        nightSegContainer.post(() -> positionNightThumb(nightModeSetting, false));
        root.addView(nightCard);

        // ---- 应用锁 ----
        LinearLayout lockCard = pageCard();
        LinearLayout lockRow = new LinearLayout(this);
        lockRow.setOrientation(LinearLayout.HORIZONTAL);
        lockRow.setGravity(Gravity.CENTER_VERTICAL);
        lockRow.setMinimumHeight(dp(56));
        LinearLayout lockTitle = new LinearLayout(this);
        lockTitle.setOrientation(LinearLayout.VERTICAL);
        lockTitle.addView(text("应用锁", 17, true, label()));
        lockTitle.addView(text("打开或切回时用指纹/面容或 PIN 解锁", 12, false, secondary()));
        lockRow.addView(lockTitle, lp(0, ViewGroup.LayoutParams.WRAP_CONTENT));
        ((LinearLayout.LayoutParams) lockTitle.getLayoutParams()).weight = 1f;
        boolean lockOn = prefs.getBoolean("appLock", false);
        final TextView lockToggle = text(lockOn ? "开" : "关", 14, true,
                lockOn ? onAccent() : secondary());
        lockToggle.setGravity(Gravity.CENTER);
        lockToggle.setBackground(rounded(lockOn ? accent()
                : Color.argb(48, 255, 255, 255), 20));
        lockToggle.setContentDescription("应用锁开关");
        lockRow.addView(lockToggle, lp(dp(64), dp(40)));
        lockRow.setClickable(true);
        lockRow.setOnClickListener(v -> {
            if (!prefs.getBoolean("appLock", false)) {
                promptSetPin(() -> {
                    prefs.edit().putBoolean("appLock", true).apply();
                    toast("应用锁已开启");
                    showPage(2);
                });
            } else {
                promptVerifyPin("关闭应用锁", () -> {
                    prefs.edit().putBoolean("appLock", false).apply();
                    toast("应用锁已关闭");
                    showPage(2);
                });
            }
        });
        lockCard.addView(lockRow);
        if (lockOn) {
            lockCard.addView(hairline());
            lockCard.addView(menuRow("●", "修改 PIN", accent(), v ->
                    promptVerifyPin("修改 PIN", () ->
                            promptSetPin(() -> toast("PIN 已修改")))));
        }
        root.addView(lockCard);

        LinearLayout excel = pageCard();
        excel.addView(text("Excel 表格", 19, true, label()));
        excel.addView(spacer(6));
        TextView excelDesc = text("导出全部账本为 .xlsx（每个账本一个工作表，另有余额汇总、差额记录与对账信息表）；"
                + "导入支持 .xlsx / .csv，按表头识别列，可追加或覆盖当前账本。",
                13, false, secondary());
        excelDesc.setLineSpacing(dp(3), 1f);
        excel.addView(excelDesc);
        excel.addView(spacer(10));
        excel.addView(menuRow("⇪", "导出 Excel", Color.rgb(0, 168, 107),
                v -> startExportExcel()));
        excel.addView(hairline());
        excel.addView(menuRow("⇩", "导入 Excel", accent(),
                v -> startImportExcel()));
        root.addView(excel);

        LinearLayout aboutCard = pageCard();
        aboutCard.addView(text("关于", 19, true, label()));
        aboutCard.addView(spacer(8));
        TextView about = text("生意账本 v5.3\n车辆买卖记账 · 数据保存在本机与你的 GitHub 私有仓库。",
                14, false, secondary());
        about.setLineSpacing(dp(4), 1f);
        aboutCard.addView(about);
        root.addView(aboutCard);
    }


    // ---------- app lock ----------
    private String hashPin(String pin, String salt) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest((salt + ":" + pin).getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : digest) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) { return ""; }
    }

    private void storePin(String pin) {
        byte[] saltBytes = new byte[16];
        new SecureRandom().nextBytes(saltBytes);
        StringBuilder sb = new StringBuilder();
        for (byte b : saltBytes) sb.append(String.format("%02x", b));
        String salt = sb.toString();
        prefs.edit().putString("pinSalt", salt)
                .putString("pinHash", hashPin(pin, salt))
                .putInt("pinLength", pin.length()).apply();
    }

    private boolean verifyPin(String pin) {
        String salt = prefs.getString("pinSalt", "");
        String expected = prefs.getString("pinHash", "");
        return !expected.isEmpty() && expected.equals(hashPin(pin, salt));
    }

    private void maybeShowAppLock() {
        if (prefs == null || rootFrame == null || lockOverlay != null) return;
        if (!prefs.getBoolean("appLock", false)) return;
        if (prefs.getString("pinHash", "").isEmpty()) return;
        boolean fromBackground = lastBackgroundAt > 0
                && System.currentTimeMillis() - lastBackgroundAt > 30000;
        if (!lockPendingOnResume && !fromBackground) return;
        lockPendingOnResume = false;
        showAppLock();
    }

    private boolean biometricAvailable() {
        if (Build.VERSION.SDK_INT < 28) return false;
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                BiometricManager bm = getSystemService(BiometricManager.class);
                return bm != null && bm.canAuthenticate(
                        BiometricManager.Authenticators.BIOMETRIC_WEAK)
                        == BiometricManager.BIOMETRIC_SUCCESS;
            }
            return true;
        } catch (Exception e) { return false; }
    }

    private void showLockPinPage() {
        if (lockBioPage != null) lockBioPage.setVisibility(View.GONE);
        if (lockPinPage != null) {
            lockPinPage.setVisibility(View.VISIBLE);
            lockPinPage.setAlpha(0f);
            lockPinPage.animate().alpha(1f).setDuration(220)
                    .setInterpolator(EASE_OUT).start();
        }
    }

    private void showLockBioPage() {
        if (lockPinPage != null) lockPinPage.setVisibility(View.GONE);
        if (lockBioPage != null) {
            lockBioPage.setVisibility(View.VISIBLE);
            lockBioPage.setAlpha(0f);
            lockBioPage.animate().alpha(1f).setDuration(220)
                    .setInterpolator(EASE_OUT).start();
        }
    }

    /** Small padlock glyph (preview14): one continuous shackle flowing
     *  into the body (no gaps/notches), keyhole cut out in bg color. */
    private View padlockGlyph(final int color, final int bgColor) {
        View v = new View(this) {
            @Override protected void onDraw(Canvas canvas) {
                super.onDraw(canvas);
                // Design box 200 x 212 units.
                float unit = Math.min(getWidth() / 200f, getHeight() / 212f);
                float ox = (getWidth() - 200f * unit) / 2f;
                float oy = (getHeight() - 212f * unit) / 2f;
                Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
                paint.setColor(color);
                // Body first: rounded rect x18..182, y102..212, r26.
                paint.setStyle(Paint.Style.FILL);
                canvas.drawRoundRect(new RectF(ox + 18 * unit, oy + 102 * unit,
                        ox + 182 * unit, oy + 212 * unit),
                        26 * unit, 26 * unit, paint);
                // Shackle: single stroked path, legs extend well into the
                // body so it merges with no gap or notch. Centerline
                // radius 54 about (100,102), thickness 18.
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(18 * unit);
                paint.setStrokeCap(Paint.Cap.BUTT);
                android.graphics.Path shackle = new android.graphics.Path();
                shackle.moveTo(ox + 46 * unit, oy + 132 * unit);
                shackle.lineTo(ox + 46 * unit, oy + 102 * unit);
                shackle.arcTo(new RectF(ox + 46 * unit, oy + 48 * unit,
                        ox + 154 * unit, oy + 156 * unit), 180, 180, false);
                shackle.lineTo(ox + 154 * unit, oy + 132 * unit);
                canvas.drawPath(shackle, paint);
                // Keyhole cutout.
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(bgColor);
                canvas.drawCircle(ox + 100 * unit, oy + 150 * unit, 18 * unit, paint);
                canvas.drawRoundRect(new RectF(ox + 92 * unit, oy + 160 * unit,
                        ox + 108 * unit, oy + 190 * unit),
                        8 * unit, 8 * unit, paint);
            }
        };
        v.setContentDescription("指纹解锁");
        return v;
    }

    private void showAppLock() {
        pinEntry = "";
        final boolean dark = nightMode;
        final int fg = dark ? Color.WHITE : Color.rgb(28, 28, 30);
        final int gray = dark ? Color.rgb(142, 142, 147) : Color.rgb(142, 142, 147);
        final int blue = dark ? Color.rgb(10, 132, 255) : Color.rgb(0, 122, 255);
        final int pillBg = dark ? Color.rgb(28, 28, 30) : Color.rgb(242, 242, 247);
        FrameLayout lock = new FrameLayout(this);
        lock.setBackgroundColor(dark ? Color.BLACK : Color.WHITE);
        lock.setClickable(true);

        // ---- Lock page (Apple style, padlock preview14) ----
        LinearLayout bioCol = new LinearLayout(this);
        bioCol.setOrientation(LinearLayout.VERTICAL);
        bioCol.setGravity(Gravity.CENTER_HORIZONTAL);
        View glyph = padlockGlyph(fg, dark ? Color.BLACK : Color.WHITE);
        glyph.setClickable(true);
        glyph.setOnClickListener(v -> tryBiometricUnlock());
        pressFeedbackAlpha(glyph);
        bioCol.addView(glyph, lp(dp(98), dp(104)));
        bioCol.addView(spacer(38));
        TextView name = text("生意账本", 28, true, fg);
        name.setGravity(Gravity.CENTER);
        bioCol.addView(name);
        bioCol.addView(spacer(10));
        TextView bioHint = text("使用指纹解锁", 15, false, gray);
        bioHint.setGravity(Gravity.CENTER);
        bioCol.addView(bioHint);
        bioCol.addView(spacer(72));
        TextView usePin = text("使用密码", 16, true, blue);
        usePin.setGravity(Gravity.CENTER);
        usePin.setBackground(ripple(rounded(pillBg, 25)));
        usePin.setClickable(true);
        usePin.setOnClickListener(v -> showLockPinPage());
        pressFeedbackAlpha(usePin);
        bioCol.addView(usePin, lp(dp(132), dp(50)));
        FrameLayout.LayoutParams bioLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bioLp.gravity = Gravity.CENTER;
        lock.addView(bioCol, bioLp);
        lockBioPage = bioCol;

        // ---- PIN page (Apple style) ----
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView pinTitle = text("输入密码", 24, true, fg);
        pinTitle.setGravity(Gravity.CENTER);
        col.addView(pinTitle);
        col.addView(spacer(10));
        lockHintView = text("请输入 PIN 解锁", 14, false, gray);
        lockHintView.setGravity(Gravity.CENTER);
        col.addView(lockHintView);
        col.addView(spacer(24));
        pinDotsBox = new LinearLayout(this);
        pinDotsBox.setOrientation(LinearLayout.HORIZONTAL);
        pinDotsBox.setGravity(Gravity.CENTER);
        col.addView(pinDotsBox);
        updatePinDots();
        col.addView(spacer(36));
        String[][] keys = {{"1","2","3"},{"4","5","6"},{"7","8","9"},{"","0","⌫"}};
        for (String[] rowKeys : keys) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER);
            for (String k : rowKeys) {
                TextView key = text(k, "⌫".equals(k) ? 22 : 28, false, fg);
                key.setGravity(Gravity.CENTER);
                if (!k.isEmpty()) {
                    if (!"⌫".equals(k))
                        key.setBackground(ripple(rounded(pillBg, 38)));
                    key.setClickable(true);
                    key.setOnClickListener(v -> onPinKey(k));
                    pressFeedbackAlpha(key);
                }
                row.addView(key, lpMargins(dp(76), dp(76), 12, 7, 12, 7));
            }
            col.addView(row);
        }
        if (biometricAvailable()) {
            col.addView(spacer(28));
            TextView useBio = text("使用指纹", 16, true, blue);
            useBio.setGravity(Gravity.CENTER);
            useBio.setBackground(ripple(rounded(pillBg, 25)));
            useBio.setClickable(true);
            useBio.setOnClickListener(v -> {
                showLockBioPage();
                tryBiometricUnlock();
            });
            pressFeedbackAlpha(useBio);
            col.addView(useBio, lp(dp(132), dp(50)));
        }
        FrameLayout.LayoutParams colLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        colLp.gravity = Gravity.CENTER;
        col.setVisibility(View.GONE);
        lock.addView(col, colLp);
        lockPinPage = col;

        rootFrame.addView(lock, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        lockOverlay = lock;
        if (biometricAvailable()) {
            tryBiometricUnlock();
        } else {
            showLockPinPage();
        }
    }

    private void updatePinDots() {
        if (pinDotsBox == null) return;
        pinDotsBox.removeAllViews();
        int len = Math.max(4, prefs.getInt("pinLength", 4));
        for (int i = 0; i < len; i++) {
            View dot = new View(this);
            GradientDrawable g = new GradientDrawable();
            g.setShape(GradientDrawable.OVAL);
            if (i < pinEntry.length()) {
                g.setColor(nightMode ? Color.WHITE : Color.rgb(28, 28, 30));
            } else {
                g.setColor(Color.TRANSPARENT);
                g.setStroke(Math.max(1, dp(1)),
                        nightMode ? Color.rgb(99, 99, 102)
                                  : Color.rgb(199, 199, 204));
            }
            dot.setBackground(g);
            pinDotsBox.addView(dot, lpMargins(dp(13), dp(13), 9, 0, 9, 0));
        }
    }

    private void onPinKey(String k) {
        long now = System.currentTimeMillis();
        if (now < pinLockoutUntil) {
            long secs = (pinLockoutUntil - now + 999) / 1000;
            if (lockHintView != null)
                lockHintView.setText("尝试次数过多，请 " + secs + " 秒后再试");
            return;
        }
        int len = Math.max(4, prefs.getInt("pinLength", 4));
        if ("⌫".equals(k)) {
            if (!pinEntry.isEmpty()) pinEntry = pinEntry.substring(0, pinEntry.length() - 1);
        } else if (pinEntry.length() < len) {
            pinEntry += k;
        }
        updatePinDots();
        if (pinEntry.length() == len) {
            if (verifyPin(pinEntry)) {
                pinAttempts = 0;
                dismissAppLock();
            } else {
                pinAttempts++;
                pinEntry = "";
                if (pinDotsBox != null) {
                    pinDotsBox.animate().translationX(dp(10)).setDuration(50)
                            .withEndAction(() -> pinDotsBox.animate().translationX(-dp(10))
                                    .setDuration(50)
                                    .withEndAction(() -> pinDotsBox.animate()
                                            .translationX(0).setDuration(50).start())
                                    .start()).start();
                }
                if (pinAttempts >= 5) {
                    pinAttempts = 0;
                    pinLockoutUntil = System.currentTimeMillis() + 30000;
                    if (lockHintView != null)
                        lockHintView.setText("尝试次数过多，请 30 秒后再试");
                } else if (lockHintView != null) {
                    lockHintView.setText("PIN 不正确，请重试");
                }
                updatePinDots();
            }
        }
    }

    private void dismissAppLock() {
        if (biometricCancel != null) { biometricCancel.cancel(); biometricCancel = null; }
        if (lockOverlay == null) return;
        final View lock = lockOverlay;
        lockOverlay = null;
        lockBioPage = null;
        lockPinPage = null;
        pinEntry = "";
        lock.animate().alpha(0f).setDuration(240).setInterpolator(EASE_OUT)
                .withEndAction(() -> {
                    ViewGroup parent = (ViewGroup) lock.getParent();
                    if (parent != null) parent.removeView(lock);
                }).start();
    }

    private void tryBiometricUnlock() {
        if (!biometricAvailable()) { showLockPinPage(); return; }
        try {
            if (biometricCancel != null) biometricCancel.cancel();
            biometricCancel = new CancellationSignal();
            BiometricPrompt prompt = new BiometricPrompt.Builder(this)
                    .setTitle("生意账本")
                    .setNegativeButton("使用密码", getMainExecutor(),
                            (dialog, which) -> showLockPinPage())
                    .build();
            prompt.authenticate(biometricCancel, getMainExecutor(),
                    new BiometricPrompt.AuthenticationCallback() {
                        @Override
                        public void onAuthenticationSucceeded(
                                BiometricPrompt.AuthenticationResult result) {
                            pinAttempts = 0;
                            dismissAppLock();
                        }
                        @Override
                        public void onAuthenticationError(int code, CharSequence msg) {
                            // User cancelled: stay on fingerprint page.
                            // Other errors (lockout, no hardware): PIN page.
                            if (code != 10 /* ERROR_USER_CANCELED */
                                    && code != 13 /* ERROR_NEGATIVE_BUTTON */
                                    && code != 5 /* ERROR_CANCELED */) {
                                showLockPinPage();
                            }
                        }
                    });
        } catch (Exception ignored) {
            showLockPinPage();
        }
    }

    private void promptSetPin(final Runnable onDone) {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        EditText pin1 = input("设置 4-6 位 PIN", "", true, true);
        pin1.setInputType(InputType.TYPE_CLASS_NUMBER
                | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        EditText pin2 = input("再次输入 PIN", "", true, true);
        pin2.setInputType(InputType.TYPE_CLASS_NUMBER
                | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        form.addView(pin1, lp(ViewGroup.LayoutParams.MATCH_PARENT, dp(52)));
        form.addView(spacer(10));
        form.addView(pin2, lp(ViewGroup.LayoutParams.MATCH_PARENT, dp(52)));
        showGlassDialog("设置 PIN", form, "确定", accent(), d -> {
            String a = pin1.getText().toString().trim();
            String b = pin2.getText().toString().trim();
            if (!a.matches("\\d{4,6}")) { toast("PIN 需为 4-6 位数字"); return; }
            if (!a.equals(b)) { toast("两次输入不一致"); return; }
            d.dismiss();
            storePin(a);
            if (onDone != null) onDone.run();
        }, null, null, "取消");
    }

    private void promptVerifyPin(String title, final Runnable onOk) {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        EditText pin = input("输入当前 PIN", "", true, true);
        pin.setInputType(InputType.TYPE_CLASS_NUMBER
                | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        form.addView(pin, lp(ViewGroup.LayoutParams.MATCH_PARENT, dp(52)));
        showGlassDialog(title, form, "确定", accent(), d -> {
            if (!verifyPin(pin.getText().toString().trim())) {
                toast("PIN 不正确");
                return;
            }
            d.dismiss();
            if (onOk != null) onOk.run();
        }, null, null, "取消");
    }

    // ---------- Excel export / import ----------
    private void startExportExcel() {
        String fileName = "生意账本-"
                + new SimpleDateFormat("yyyyMMdd", Locale.CHINA).format(new Date())
                + ".xlsx";
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType(XLSX_MIME);
        intent.putExtra(Intent.EXTRA_TITLE, fileName);
        try {
            startActivityForResult(intent, REQ_EXPORT_EXCEL);
        } catch (Exception e) {
            toast("无法打开文件保存界面：" + e.getMessage());
        }
    }

    private void startImportExcel() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        intent.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{
                XLSX_MIME, "text/csv", "text/comma-separated-values",
                "application/octet-stream"});
        try {
            startActivityForResult(intent, REQ_IMPORT_EXCEL);
        } catch (Exception e) {
            toast("无法打开文件选择界面：" + e.getMessage());
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent result) {
        super.onActivityResult(requestCode, resultCode, result);
        if (resultCode != RESULT_OK || result == null || result.getData() == null) return;
        Uri uri = result.getData();
        if (requestCode == REQ_EXPORT_EXCEL) exportExcelTo(uri);
        else if (requestCode == REQ_IMPORT_EXCEL) importExcelFrom(uri);
    }

    private String displayName(Uri uri) {
        try (Cursor cursor = getContentResolver().query(uri, null, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                int idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (idx >= 0) {
                    String name = cursor.getString(idx);
                    if (name != null && !name.isEmpty()) return name;
                }
            }
        } catch (Exception ignored) { }
        return "所选文件";
    }

    /** All ledgers -> one sheet each, plus a 余额汇总 sheet. */
    private List<ExcelIO.Sheet> buildExportSheets() {
        List<ExcelIO.Sheet> sheets = new ArrayList<>();
        ExcelIO.Sheet summary = new ExcelIO.Sheet("余额汇总");
        summary.widths = new double[]{22, 15, 15, 15, 15, 17, 15, 15, 15, 12};
        summary.row("账本", "微信", "支付宝", "银行卡", "总余额",
                "车辆金额（在售＋应收）", "借款（未收）", "总计", "累计利润", "已售台数");
        JSONArray arr = ledgers();
        for (int i = 0; i < arr.length(); i++) {
            JSONObject ledger = arr.optJSONObject(i);
            if (ledger == null) continue;
            String name = ledger.optString("name", "账本 " + (i + 1));
            ExcelIO.Sheet sheet = new ExcelIO.Sheet(name);
            sheet.widths = new double[]{14, 10, 26, 15, 15, 15, 15, 12, 14, 15};
            sheet.row("日期", "分类", "名称", "购买价格", "整备支出", "售出价格", "利润", "状态",
                    "欠款人", "购买成本");
            List<JSONObject> vs = ledgerVehicles(ledger);
            Collections.sort(vs, (a, b) -> a.optString("date", "")
                    .compareTo(b.optString("date", "")));
            for (JSONObject v : vs) {
                double purchase = v.optDouble("purchase", 0);
                double refurb = v.optDouble("refurb", 0);
                boolean sold = hasSale(v);
                boolean loan = isLoan(v);
                boolean rec = isReceivable(v);
                boolean realized = rec ? (receivableSettled(v) && hasCost(v))
                        : loan ? loanSettled(v) : sold;
                sheet.row(v.optString("date", ""),
                        rec ? "应收" : loan ? "借款" : "车辆",
                        v.optString("name", ""),
                        purchase, refurb,
                        sold ? (Object) v.optDouble("sale", 0) : null,
                        realized ? (Object) entryProfit(v) : null,
                        rec ? (receivableSettled(v) ? "已结清" : "未结清")
                                : loan ? (loanSettled(v) ? "已结清" : "未结清")
                                : (sold ? "已售出" : "在售"),
                        rec ? v.optString("debtor", "") : "",
                        rec && hasCost(v) ? (Object) v.optDouble("cost", 0) : null);
            }
            sheets.add(sheet);

            JSONObject b = ledger.optJSONObject("balances");
            double wechat = b == null ? 0 : b.optDouble("wechat", 0);
            double alipay = b == null ? 0 : b.optDouble("alipay", 0);
            double bank = b == null ? 0 : b.optDouble("bank", 0);
            double balanceTotal = totalBalance(ledger);
            double vehicleAmount = 0, loanAmount = 0, profit = 0;
            int soldCount = 0;
            for (JSONObject v : ledgerVehicles(ledger)) {
                if (isLoan(v)) loanAmount += tiedAmount(v);
                else vehicleAmount += tiedAmount(v);
                profit += entryProfit(v);
                if (!isLoan(v) && !isReceivable(v) && hasSale(v)) soldCount++;
            }
            summary.row(name, wechat, alipay, bank, balanceTotal,
                    vehicleAmount, loanAmount,
                    balanceTotal + vehicleAmount + loanAmount, profit,
                    (double) soldCount);
        }
        sheets.add(summary);

        // Reconcile differences for every ledger, plus each ledger's
        // reconcile baseline so an import can restore it exactly.
        ExcelIO.Sheet diffSheet = new ExcelIO.Sheet("差额记录");
        diffSheet.widths = new double[]{22, 14, 16, 34};
        diffSheet.row("账本", "日期", "差额", "备注");
        ExcelIO.Sheet recSheet = new ExcelIO.Sheet("对账信息");
        recSheet.widths = new double[]{22, 16, 16, 18, 18};
        recSheet.row("账本", "上次对账日期", "上次总计", "上次累计利润",
                "手动实际收益");
        for (int i = 0; i < arr.length(); i++) {
            JSONObject ledger = arr.optJSONObject(i);
            if (ledger == null) continue;
            String name = ledger.optString("name", "账本 " + (i + 1));
            JSONArray entries = ledger.optJSONArray("livingEntries");
            if (entries != null) {
                List<JSONObject> sorted = new ArrayList<>();
                for (int j = 0; j < entries.length(); j++) {
                    JSONObject e = entries.optJSONObject(j);
                    if (e != null) sorted.add(e);
                }
                Collections.sort(sorted, (a, b) -> a.optString("date", "")
                        .compareTo(b.optString("date", "")));
                for (JSONObject e : sorted)
                    diffSheet.row(name, e.optString("date", ""),
                            e.optDouble("amount", 0), e.optString("note", ""));
            }
            JSONObject rec = ledger.optJSONObject("lastReconcile");
            Double manualActual = manualActualProfit(ledger);
            if (rec != null || manualActual != null)
                recSheet.row(name,
                        rec != null ? rec.optString("date", "") : "",
                        rec != null ? (Object) rec.optDouble("total", 0) : null,
                        rec != null ? (Object) rec.optDouble("cumulativeProfit", 0)
                                : null,
                        manualActual != null ? (Object) manualActual : null);
        }
        sheets.add(diffSheet);
        sheets.add(recSheet);
        return sheets;
    }

    private List<JSONObject> ledgerVehicles(JSONObject ledger) {
        List<JSONObject> vs = new ArrayList<>();
        JSONArray arr = ledger.optJSONArray("vehicles");
        if (arr != null)
            for (int i = 0; i < arr.length(); i++) {
                JSONObject v = arr.optJSONObject(i);
                if (v != null) vs.add(v);
            }
        return vs;
    }

    private void exportExcelTo(final Uri uri) {
        final List<ExcelIO.Sheet> sheets = buildExportSheets();
        final int vehicleTotal = totalVehicleCount();
        toast("正在导出 Excel…");
        ioExecutor.execute(() -> {
            try (OutputStream out = getContentResolver().openOutputStream(uri, "wt")) {
                if (out == null) throw new Exception("无法写入所选位置");
                ExcelIO.writeXlsx(out, sheets);
                main.post(() -> toast("已导出 Excel："
                        + ledgers().length() + " 个账本、" + vehicleTotal + " 条记录"));
            } catch (Exception e) {
                main.post(() -> toast("导出失败：" + e.getMessage()));
            }
        });
    }

    private static class ImportResult {
        final JSONArray vehicles = new JSONArray();
        final JSONArray livingEntries = new JSONArray();
        JSONObject reconcile; // restored 对账起点， or null
        Double manualActual; // 手动实际收益 from 对账信息， or null
        boolean hasReconcileInfo; // 对账信息 row found for this ledger
        int sheetCount, skipped, sold, unsold, loans, receivables;
        double[] balances; // wechat, alipay, bank, totalBalance(or NaN) from 余额汇总， or null
    }

    private void importExcelFrom(final Uri uri) {
        final String fileName = displayName(uri);
        toast("正在读取 " + fileName + "…");
        ioExecutor.execute(() -> {
            try {
                byte[] bytes;
                try (InputStream in = getContentResolver().openInputStream(uri)) {
                    if (in == null) throw new Exception("无法读取所选文件");
                    bytes = ExcelIO.readAll(in, 20 * 1024 * 1024);
                }
                List<ExcelIO.ParsedSheet> sheets;
                boolean isZip = bytes.length > 2 && bytes[0] == 'P' && bytes[1] == 'K';
                if (isZip) sheets = ExcelIO.readXlsx(new java.io.ByteArrayInputStream(bytes));
                else if (fileName.toLowerCase(Locale.ROOT).endsWith(".xls"))
                    throw new Exception("暂不支持旧版 .xls，请在 Excel 里另存为 .xlsx 后再导入");
                else sheets = Collections.singletonList(ExcelIO.readCsv(bytes));
                final ImportResult parsed = parseImport(sheets);
                main.post(() -> showImportPreview(fileName, parsed));
            } catch (Exception e) {
                String msg = e.getMessage();
                main.post(() -> toast("导入失败："
                        + (msg == null || msg.isEmpty() ? "文件无法解析" : msg)));
            }
        });
    }

    /** Flexible header-based parsing: column order follows the header
        names, so both this app's export and hand-made sheets work. */
    private ImportResult parseImport(List<ExcelIO.ParsedSheet> sheets) throws Exception {
        ImportResult result = new ImportResult();
        String today = new SimpleDateFormat("yyyy-MM-dd", Locale.CHINA).format(new Date());
        for (ExcelIO.ParsedSheet sheet : sheets) {
            if (sheet.name.trim().equals("余额汇总")) {
                result.balances = parseBalancesSheet(sheet);
                continue;
            }
            if (sheet.name.trim().equals("差额记录")
                    || sheet.name.trim().equals("生活支出")) {
                parseDifferenceSheet(sheet, result);
                continue;
            }
            if (sheet.name.trim().equals("对账信息")) {
                parseReconcileSheet(sheet, result);
                continue;
            }
            int headerRow = -1;
            int[] cols = null; // date, name, purchase, refurb, sale, status, type, debtor, cost
            for (int r = 0; r < Math.min(sheet.rows.size(), 10); r++) {
                int[] found = mapHeader(sheet.rows.get(r));
                if (found != null) { headerRow = r; cols = found; break; }
            }
            int startRow;
            if (cols == null) {
                // No recognisable header: assume export column order.
                cols = new int[]{0, 2, 3, 4, 5, 7, 1, 8, 9}; // export order incl. 分类/欠款人/购买成本
                startRow = 0;
            } else {
                startRow = headerRow + 1;
            }
            boolean sheetUsed = false;
            for (int r = startRow; r < sheet.rows.size(); r++) {
                List<String> row = sheet.rows.get(r);
                String name = cell(row, cols[1]).trim();
                if (name.isEmpty() || isSummaryLabel(name)
                        || isSummaryLabel(cell(row, cols[0]).trim())) {
                    if (!isRowBlank(row)) result.skipped++;
                    continue;
                }
                JSONObject v = new JSONObject();
                v.put("id", UUID.randomUUID().toString());
                String date = normalizeDate(cell(row, cols[0]));
                v.put("date", date != null ? date : today);
                v.put("name", name);
                String typeText = cell(row, cols[6]).trim();
                String status = cell(row, cols[5]).trim();
                boolean rec = typeText.contains("应收")
                        || typeText.equalsIgnoreCase("receivable");
                boolean loan = !rec && (typeText.contains("借款")
                        || typeText.equalsIgnoreCase("loan")
                        || status.contains("结清"));
                v.put("type", rec ? "receivable" : loan ? "loan" : "car");
                if (rec) {
                    v.put("debtor", cell(row, cols[7]).trim());
                    Double cost = parseMoneyOrNull(cell(row, cols[8]));
                    if (cost != null) v.put("cost", cost.doubleValue());
                }
                double purchase = moneyOrZero(cell(row, cols[2]));
                v.put("purchase", purchase);
                v.put("refurb", (loan || rec) ? 0
                        : moneyOrZero(cell(row, cols[3])));
                String saleText = cell(row, cols[4]).trim();
                Double sale = saleText.isEmpty() ? null : parseMoneyOrNull(saleText);
                if (sale == null && status.contains("已售")) sale = 0.0;
                if (sale == null && (loan || rec) && status.contains("已结清"))
                    sale = purchase;
                if (sale == null) {
                    v.put("sale", JSONObject.NULL);
                    if (!loan && !rec) result.unsold++;
                } else {
                    v.put("sale", sale.doubleValue());
                    if (!loan && !rec) result.sold++;
                }
                if (loan) result.loans++;
                if (rec) result.receivables++;
                result.vehicles.put(v);
                sheetUsed = true;
            }
            if (sheetUsed) result.sheetCount++;
        }
        return result;
    }

    private double[] parseBalancesSheet(ExcelIO.ParsedSheet sheet) {
        int headerRow = -1;
        int ledgerCol = -1, wechatCol = -1, alipayCol = -1, bankCol = -1, totalCol = -1;
        for (int r = 0; r < Math.min(sheet.rows.size(), 10); r++) {
            List<String> row = sheet.rows.get(r);
            int w = findCol(row, "微信"), a = findCol(row, "支付宝"), b = findCol(row, "银行卡");
            if (w >= 0 && a >= 0 && b >= 0) {
                headerRow = r;
                ledgerCol = findCol(row, "账本");
                totalCol = findCol(row, "总余额", "余额总计");
                wechatCol = w; alipayCol = a; bankCol = b;
                break;
            }
        }
        if (headerRow < 0) return null;
        double[] only = null;
        int dataRows = 0;
        for (int r = headerRow + 1; r < sheet.rows.size(); r++) {
            List<String> row = sheet.rows.get(r);
            if (isRowBlank(row)) continue;
            Double total = totalCol >= 0
                    ? parseMoneyOrNull(cell(row, totalCol)) : null;
            double[] values = new double[]{
                    moneyOrZero(cell(row, wechatCol)),
                    moneyOrZero(cell(row, alipayCol)),
                    moneyOrZero(cell(row, bankCol)),
                    total != null ? total.doubleValue() : Double.NaN};
            dataRows++;
            only = values;
            if (ledgerCol >= 0
                    && cell(row, ledgerCol).trim().equals(currentLedgerName()))
                return values;
        }
        return dataRows == 1 ? only : null;
    }

    /** 差额记录 sheet: rows for the current ledger (or unlabelled rows). */
    private void parseDifferenceSheet(ExcelIO.ParsedSheet sheet,
                                      ImportResult result) throws Exception {
        int headerRow = -1, ledgerCol = -1, dateCol = -1, amountCol = -1, noteCol = -1;
        for (int r = 0; r < Math.min(sheet.rows.size(), 10); r++) {
            List<String> row = sheet.rows.get(r);
            int amount = findCol(row, "差额", "金额");
            if (amount >= 0) {
                headerRow = r;
                ledgerCol = findCol(row, "账本");
                dateCol = findCol(row, "日期");
                amountCol = amount;
                noteCol = findCol(row, "备注");
                break;
            }
        }
        if (headerRow < 0) return;
        for (int r = headerRow + 1; r < sheet.rows.size(); r++) {
            List<String> row = sheet.rows.get(r);
            if (isRowBlank(row)) continue;
            String ledgerName = cell(row, ledgerCol).trim();
            if (!ledgerName.isEmpty() && !ledgerName.equals(currentLedgerName()))
                continue;
            Double amount = parseMoneyOrNull(cell(row, amountCol));
            if (amount == null) continue;
            JSONObject entry = new JSONObject();
            entry.put("id", UUID.randomUUID().toString());
            String date = normalizeDate(cell(row, dateCol));
            entry.put("date", date != null ? date : todayStr());
            entry.put("amount", amount.doubleValue());
            String note = cell(row, noteCol).trim();
            entry.put("note", note.isEmpty() ? "对账差额" : note);
            result.livingEntries.put(entry);
        }
    }

    /** 对账信息 sheet: baseline + manual 实际收益 for the current
        ledger, if present. A row with blank 上次总计 means no baseline
        yet (manual 实际收益 only). */
    private void parseReconcileSheet(ExcelIO.ParsedSheet sheet,
                                     ImportResult result) throws Exception {
        int headerRow = -1, ledgerCol = -1, dateCol = -1, totalCol = -1,
                profitCol = -1, manualCol = -1;
        for (int r = 0; r < Math.min(sheet.rows.size(), 10); r++) {
            List<String> row = sheet.rows.get(r);
            int total = findCol(row, "上次总计", "总计");
            int manual = findCol(row, "手动实际收益", "实际收益");
            if (total >= 0 || manual >= 0) {
                headerRow = r;
                ledgerCol = findCol(row, "账本");
                dateCol = findCol(row, "上次对账日期", "日期");
                totalCol = total;
                profitCol = findCol(row, "上次累计利润", "累计利润");
                manualCol = manual;
                break;
            }
        }
        if (headerRow < 0) return;
        JSONObject onlyRec = null;
        Double onlyManual = null;
        int dataRows = 0;
        for (int r = headerRow + 1; r < sheet.rows.size(); r++) {
            List<String> row = sheet.rows.get(r);
            if (isRowBlank(row)) continue;
            JSONObject rec = null;
            if (!cell(row, totalCol).trim().isEmpty()) {
                rec = new JSONObject();
                String date = normalizeDate(cell(row, dateCol));
                rec.put("date", date != null ? date : todayStr());
                rec.put("total", moneyOrZero(cell(row, totalCol)));
                rec.put("cumulativeProfit", moneyOrZero(cell(row, profitCol)));
            }
            Double manual = manualCol >= 0
                    ? parseMoneyOrNull(cell(row, manualCol)) : null;
            dataRows++;
            onlyRec = rec;
            onlyManual = manual;
            if (cell(row, ledgerCol).trim().equals(currentLedgerName())) {
                result.reconcile = rec;
                result.manualActual = manual;
                result.hasReconcileInfo = true;
                return;
            }
        }
        if (dataRows == 1) {
            result.reconcile = onlyRec;
            result.manualActual = onlyManual;
            result.hasReconcileInfo = true;
        }
    }

    private int[] mapHeader(List<String> row) {
        int name = findCol(row, "车辆名称", "车名", "车辆名", "名称", "车辆");
        if (name < 0) return null;
        int date = findCol(row, "日期", "购入日期", "购买日期", "买入日期");
        int purchase = findCol(row, "购买价格", "购入价格", "买入价格", "购买价",
                "应收金额", "应收", "借款金额", "借款");
        if (date < 0 && purchase < 0) return null;
        return new int[]{date, name,
                purchase >= 0 ? purchase : findCol(row, "借款金额", "借款"),
                findCol(row, "整备支出", "整备费用", "整备", "维修支出", "整备成本"),
                findCol(row, "售出价格", "卖出价格", "销售价格", "售价", "卖价",
                        "已收回金额", "已收回", "已收金额", "已收"),
                findCol(row, "状态"),
                findCol(row, "分类", "类型"),
                findCol(row, "欠款人"),
                findCol(row, "购买成本", "成本")};
    }

    private int findCol(List<String> row, String... names) {
        for (String wanted : names)
            for (int i = 0; i < row.size(); i++)
                if (normalizeHeader(row.get(i)).equals(wanted)) return i;
        return -1;
    }

    private String normalizeHeader(String s) {
        if (s == null) return "";
        return s.trim().replaceAll("\\s+", "")
                .replaceAll("[（(][^）)]*[）)]", "");
    }

    private String cell(List<String> row, int col) {
        if (col < 0 || col >= row.size() || row.get(col) == null) return "";
        return row.get(col);
    }

    private boolean isRowBlank(List<String> row) {
        for (String s : row) if (s != null && !s.trim().isEmpty()) return false;
        return true;
    }

    private boolean isSummaryLabel(String s) {
        return s.equals("合计") || s.equals("总计") || s.equals("余额")
                || s.equals("余额总计") || s.equals("总余额")
                || s.startsWith("车辆金额");
    }

    private double moneyOrZero(String s) {
        Double v = parseMoneyOrNull(s);
        return v == null ? 0 : v;
    }

    private Double parseMoneyOrNull(String s) {
        if (s == null) return null;
        s = s.trim().replace(",", "").replace("，", "")
                .replace("¥", "").replace("￥", "").replace("元", "")
                .replaceAll("\\s+", "");
        if (s.isEmpty() || s.equals("-") || s.equals("—")) return null;
        boolean negative = s.startsWith("(") && s.endsWith(")");
        if (negative) s = s.substring(1, s.length() - 1);
        try {
            double v = Double.parseDouble(s);
            return negative ? -v : v;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** Accept yyyy-MM-dd, yyyy/MM/dd, yyyy年M月d日, yyyyMMdd and
        raw Excel serials; return null when unrecognisable. */
    private String normalizeDate(String s) {
        if (s == null) return null;
        s = s.trim();
        if (s.isEmpty()) return null;
        try {
            double serial = Double.parseDouble(s);
            if (serial > 20000 && serial < 80000)
                return ExcelIO.serialToDate(serial);
            return null;
        } catch (NumberFormatException ignored) { }
        String digits = s.replaceAll("[^0-9]", " ").trim();
        String[] parts = digits.isEmpty() ? new String[0] : digits.split("\\s+");
        try {
            int y, m, d;
            if (parts.length == 1 && parts[0].length() == 8) {
                y = Integer.parseInt(parts[0].substring(0, 4));
                m = Integer.parseInt(parts[0].substring(4, 6));
                d = Integer.parseInt(parts[0].substring(6, 8));
            } else if (parts.length >= 3) {
                if (parts[0].length() == 4) {
                    y = Integer.parseInt(parts[0]);
                    m = Integer.parseInt(parts[1]);
                    d = Integer.parseInt(parts[2]);
                } else if (parts[2].length() == 4) {
                    y = Integer.parseInt(parts[2]);
                    m = Integer.parseInt(parts[0]);
                    d = Integer.parseInt(parts[1]);
                } else return null;
            } else return null;
            if (y < 1900 || y > 2100 || m < 1 || m > 12 || d < 1 || d > 31)
                return null;
            return String.format(Locale.CHINA, "%04d-%02d-%02d", y, m, d);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static double importTotalBalance(ImportResult parsed) {
        if (parsed.balances != null && parsed.balances.length > 3
                && !Double.isNaN(parsed.balances[3]))
            return parsed.balances[3];
        return parsed.balances == null ? 0
                : parsed.balances[0] + parsed.balances[1] + parsed.balances[2];
    }

    private void showImportPreview(String fileName, final ImportResult parsed) {
        int count = parsed.vehicles.length();
        if (count == 0 && parsed.balances == null
                && parsed.livingEntries.length() == 0
                && parsed.manualActual == null) {
            toast("没有找到可导入的记录，请确认表格包含「名称」等表头");
            return;
        }
        StringBuilder msg = new StringBuilder();
        msg.append("文件：").append(fileName).append("\n");
        if (count > 0) {
            msg.append("识别到 ").append(count).append(" 条记录（在售 ")
               .append(parsed.unsold).append(" · 已售出 ").append(parsed.sold)
               .append(" · 借款 ").append(parsed.loans)
               .append(" · 应收 ").append(parsed.receivables).append("）");
            if (parsed.sheetCount > 1)
                msg.append("，来自 ").append(parsed.sheetCount).append(" 个工作表，将合并导入");
            msg.append("\n目标账本：「").append(currentLedgerName()).append("」（当前 ")
               .append(vehicles().length()).append(" 条）\n");
            msg.append("「追加导入」保留现有记录；「覆盖导入」会替换当前账本的全部记录。");
        }
        if (parsed.balances != null)
            msg.append("\n同时将更新余额：微信 ").append(money(parsed.balances[0]))
               .append(" · 支付宝 ").append(money(parsed.balances[1]))
               .append(" · 银行卡 ").append(money(parsed.balances[2]))
               .append(" · 总余额 ").append(money(importTotalBalance(parsed)));
        if (parsed.livingEntries.length() > 0)
            msg.append("\n同时将导入 ").append(parsed.livingEntries.length())
               .append(" 条差额记录（追加保留现有，覆盖则替换）。");
        msg.append(parsed.reconcile != null
                ? "\n对账起点将按表格里的「对账信息」恢复。"
                : "\n导入后将以导入后的总计作为新的对账起点。");
        if (parsed.manualActual != null)
            msg.append("\n实际收益将按手动填写的 ")
               .append(signedMoney(parsed.manualActual)).append(" 恢复。");
        if (parsed.skipped > 0)
            msg.append("\n已跳过 ").append(parsed.skipped).append(" 行无车名/汇总行。");
        TextView content = text(msg.toString(), 15, false, secondary());
        content.setLineSpacing(dp(4), 1f);
        showGlassDialog("导入 Excel", content,
                count > 0 ? "追加导入"
                        : parsed.balances != null ? "更新余额" : "导入差额记录", accent(),
                d -> { d.dismiss(); applyImport(parsed, false); },
                count > 0 || parsed.livingEntries.length() > 0 ? "覆盖导入" : null,
                count > 0 || parsed.livingEntries.length() > 0
                        ? d -> { d.dismiss(); applyImport(parsed, true); } : null,
                "取消");
    }

    private void applyImport(ImportResult parsed, boolean replace) {
        try {
            if (replace) {
                currentLedger().put("vehicles", parsed.vehicles);
            } else if (parsed.vehicles.length() > 0) {
                JSONArray existing = vehicles();
                // vehicles() may return a detached array if the key was
                // missing; always write the merged array back.
                JSONArray merged = new JSONArray();
                for (int i = 0; i < existing.length(); i++) merged.put(existing.get(i));
                for (int i = 0; i < parsed.vehicles.length(); i++)
                    merged.put(parsed.vehicles.get(i));
                currentLedger().put("vehicles", merged);
            }
            if (parsed.balances != null) {
                JSONObject b = balances();
                b.put("wechat", parsed.balances[0]);
                b.put("alipay", parsed.balances[1]);
                b.put("bank", parsed.balances[2]);
                currentLedger().put("balances", b);
                // Imported records never auto-deduct (historical); the
                // pool comes from the sheet, or the account sum for
                // old-format files without a 总余额 column.
                currentLedger().put("totalBalance",
                        round2(importTotalBalance(parsed)));
            }
            if (parsed.livingEntries.length() > 0) {
                if (replace) {
                    currentLedger().put("livingEntries", parsed.livingEntries);
                } else {
                    JSONArray merged = new JSONArray();
                    JSONArray existing = livingEntries(currentLedger());
                    for (int i = 0; i < existing.length(); i++)
                        merged.put(existing.get(i));
                    for (int i = 0; i < parsed.livingEntries.length(); i++)
                        merged.put(parsed.livingEntries.get(i));
                    currentLedger().put("livingEntries", merged);
                }
            }
            // Restore the exported baseline, or re-baseline at the
            // post-import total so imported changes are not later
            // misread as a reconcile difference.
            if (parsed.reconcile != null) {
                currentLedger().put("lastReconcile", parsed.reconcile);
            } else {
                double[] totals = ledgerTotals(currentLedger());
                JSONObject baseline = new JSONObject();
                baseline.put("date", todayStr());
                baseline.put("total", round2(totals[2]));
                baseline.put("cumulativeProfit", round2(totals[3]));
                currentLedger().put("lastReconcile", baseline);
            }
            // Manual 实际收益: restore/clear exactly as exported when
            // the sheet carried 对账信息； a plain vehicle sheet without
            // it leaves the current manual value untouched.
            if (parsed.hasReconcileInfo) {
                if (parsed.manualActual != null)
                    currentLedger().put("manualActualProfit",
                            parsed.manualActual.doubleValue());
                else
                    currentLedger().remove("manualActualProfit");
            }
            saveLocal(true); // marks updatedAt for GitHub sync
            refresh();
            toast("导入完成：「" + currentLedgerName() + "」现有 "
                    + vehicles().length() + " 条记录");
            showPage(0);
        } catch (Exception e) {
            toast("导入失败：" + e.getMessage());
        }
    }

    // ---------- multi-ledger ----------
    private void switchLedger(JSONObject ledger) {
        try {
            data.put("currentLedgerId", ledger.optString("id"));
        } catch (Exception ignored) { }
        saveLocal(false); // selection persists across restarts, syncs on upload
        searchQuery = "";
        if (searchInput != null && !searchInput.getText().toString().isEmpty())
            searchInput.setText("");
        if (homeScroll != null) homeScroll.scrollTo(0, 0);
        updateLedgerLabels();
        refresh();
    }

    private void buildLedgersPage(LinearLayout root) {
        LinearLayout card = pageCard();
        JSONArray arr = ledgers();
        String currentId = data.optString("currentLedgerId", "");
        for (int i = 0; i < arr.length(); i++) {
            final JSONObject ledger = arr.optJSONObject(i);
            if (ledger == null) continue;
            final boolean isCurrent = ledger.optString("id").equals(currentId);
            if (i > 0) { card.addView(hairline()); card.addView(spacer(6)); }

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding(dp(12), dp(10), dp(12), dp(10));
            row.setBackground(ripple(rounded(
                    isCurrent ? accentAlpha(30) : Color.TRANSPARENT, 18)));
            row.setClickable(true);
            row.setOnClickListener(v -> {
                if (!isCurrent) {
                    switchLedger(ledger);
                    toast("已切换到「" + ledger.optString("name", "") + "」");
                }
                showPage(0);
            });
            pressFeedbackAlpha(row);

            LinearLayout top = new LinearLayout(this);
            top.setOrientation(LinearLayout.HORIZONTAL);
            top.setGravity(Gravity.CENTER_VERTICAL);
            TextView nm = text(ledger.optString("name", "账本"), 17, true, label());
            top.addView(nm, lp(0, ViewGroup.LayoutParams.WRAP_CONTENT));
            ((LinearLayout.LayoutParams) nm.getLayoutParams()).weight = 1f;
            if (isCurrent) top.addView(text("✓ 当前", 14, true, accent()));
            row.addView(top);
            row.addView(spacer(4));

            double balanceTotal = totalBalance(ledger);
            JSONArray ledgerVehicles = ledger.optJSONArray("vehicles");
            int count = ledgerVehicles == null ? 0 : ledgerVehicles.length();
            double vehicleAmount = 0, loanAmount = 0;
            for (int j = 0; j < count; j++) {
                JSONObject v = ledgerVehicles.optJSONObject(j);
                if (v == null) continue;
                if (isLoan(v)) loanAmount += tiedAmount(v);
                else vehicleAmount += tiedAmount(v);
            }
            row.addView(fitNumber(text(count + " 条 · 总计 "
                    + money(balanceTotal + vehicleAmount + loanAmount)
                    + "（总余额 " + money(balanceTotal)
                    + " ＋ 车辆 " + money(vehicleAmount)
                    + (loanAmount > 0 ? " ＋ 借款 " + money(loanAmount) : "")
                    + "）",
                    13, false, secondary()), 13, 10));
            row.addView(spacer(10));

            LinearLayout actions = new LinearLayout(this);
            actions.setOrientation(LinearLayout.HORIZONTAL);
            Button rename = pillButton("重命名", Color.argb(48, 255, 255, 255), label(),
                    v -> renameLedgerDialog(ledger));
            rename.setTextSize(14);
            actions.addView(rename, lpMargins(0, dp(44), 0, 0, 8, 0));
            ((LinearLayout.LayoutParams) rename.getLayoutParams()).weight = 1f;
            Button delete = pillButton("删除账本", Color.argb(52, 255, 80, 80),
                    Color.rgb(255, 120, 120), v -> confirmDeleteLedger(ledger));
            delete.setTextSize(14);
            if (arr.length() <= 1) delete.setAlpha(0.4f);
            actions.addView(delete, lp(0, dp(44)));
            ((LinearLayout.LayoutParams) delete.getLayoutParams()).weight = 1f;
            row.addView(actions);
            card.addView(row);
        }
        root.addView(card);

        Button add = pillButton("＋  新建账本", accent(), onAccent(),
                v -> createLedgerDialog());
        add.setBackground(ripple(glassAccent(999)));
        root.addView(add, lp(ViewGroup.LayoutParams.MATCH_PARENT, dp(56)));
        root.addView(spacer(14));
        TextView note = text("切换账本后，主页的车辆、利润、三个账户余额和总余额都会随之切换。"
                + "所有账本一起保存在本机，并随 GitHub 同步到私有仓库。",
                13, false, secondary());
        note.setLineSpacing(dp(4), 1f);
        root.addView(note);
    }

    private void createLedgerDialog() {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.addView(fieldLabel("账本名称"));
        final EditText e = input("例如：二手车账本", "", false, false);
        form.addView(e, lp(ViewGroup.LayoutParams.MATCH_PARENT, dp(54)));
        showGlassDialog("新建账本", form, "创建并切换", accent(), d -> {
            String name = e.getText().toString().trim();
            if (name.isEmpty()) { toast("请填写账本名称"); return; }
            try {
                JSONObject ledger = newLedger(name);
                ledgers().put(ledger);
                data.put("currentLedgerId", ledger.optString("id"));
            } catch (Exception ignored) { }
            saveLocal(true);
            searchQuery = "";
            if (searchInput != null && !searchInput.getText().toString().isEmpty())
                searchInput.setText("");
            if (homeScroll != null) homeScroll.scrollTo(0, 0);
            updateLedgerLabels();
            refresh();
            d.dismiss();
            toast("已创建并切换到「" + name + "」");
            showPage(0);
        }, null, null, "取消");
    }

    private void renameLedgerDialog(final JSONObject ledger) {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.addView(fieldLabel("账本名称"));
        final EditText e = input("账本名称", ledger.optString("name", ""), false, false);
        e.setSelection(e.getText().length());
        form.addView(e, lp(ViewGroup.LayoutParams.MATCH_PARENT, dp(54)));
        showGlassDialog("重命名账本", form, "保存", accent(), d -> {
            String name = e.getText().toString().trim();
            if (name.isEmpty()) { toast("请填写账本名称"); return; }
            try { ledger.put("name", name); } catch (Exception ignored) { }
            saveLocal(true);
            updateLedgerLabels();
            refresh();
            d.dismiss();
            if (currentPage == 3) showPage(3);
        }, null, null, "取消");
    }

    private void confirmDeleteLedger(final JSONObject ledger) {
        if (ledgers().length() <= 1) {
            toast("至少保留一个账本，不能删除最后一个");
            return;
        }
        TextView msg = text("确定删除账本「" + ledger.optString("name", "")
                + "」吗？其中的车辆记录和余额会一并删除，同步上传后云端也会更新。",
                15, false, secondary());
        msg.setLineSpacing(dp(4), 1f);
        showGlassDialog("删除账本", msg, "删除", RED, d -> {
            JSONArray arr = ledgers();
            JSONArray next = new JSONArray();
            for (int i = 0; i < arr.length(); i++) {
                JSONObject item = arr.optJSONObject(i);
                if (item != null && item != ledger) next.put(item);
            }
            try {
                data.put("ledgers", next);
                if (ledger.optString("id").equals(data.optString("currentLedgerId", ""))) {
                    JSONObject first = next.optJSONObject(0);
                    data.put("currentLedgerId",
                            first != null ? first.optString("id") : "");
                }
            } catch (Exception ignored) { }
            saveLocal(true);
            updateLedgerLabels();
            refresh();
            d.dismiss();
            toast("已删除账本，当前为「" + currentLedgerName() + "」");
            if (currentPage == 3) showPage(3);
        }, null, null, "取消");
    }

    private void openDrawer(boolean animate) {
        if (drawerOverlay == null) return;
        drawerOpen = true;
        setDockHidden(true, true);
        setDrawerLayers(true);
        if (animate) animateDrawerTo(1f, 300);
        else applyDrawerProgress(1f);
    }

    private void closeDrawer(boolean animate) {
        if (drawerOverlay == null) return;
        drawerOpen = false;
        if (currentPage == 0) setDockHidden(false, true);
        onDrawerClosed();
        if (animate) animateDrawerTo(0f, 280);
        else applyDrawerProgress(0f);
    }

    /** Smooth height expand/collapse for the 主题色 color list. */
    private void animateExpand(final View view, boolean expand) {
        int widthSpec = View.MeasureSpec.makeMeasureSpec(
                Math.max(1, view.getWidth() > 0 ? view.getWidth()
                        : getResources().getDisplayMetrics().widthPixels - dp(84)),
                View.MeasureSpec.EXACTLY);
        view.measure(widthSpec,
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        final int target = view.getMeasuredHeight();
        final int start = expand ? 0 : view.getHeight();
        if (expand) {
            view.getLayoutParams().height = 0;
            view.setVisibility(View.VISIBLE);
            view.setAlpha(0f);
        }
        ValueAnimator anim = ValueAnimator.ofInt(start, expand ? target : 0);
        anim.setDuration(300);
        anim.setInterpolator(EASE_OUT);
        anim.addUpdateListener(a -> {
            view.getLayoutParams().height = (Integer) a.getAnimatedValue();
            view.requestLayout();
        });
        anim.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator a) {
                if (expand) {
                    view.getLayoutParams().height =
                            ViewGroup.LayoutParams.WRAP_CONTENT;
                } else {
                    view.setVisibility(View.GONE);
                    view.getLayoutParams().height =
                            ViewGroup.LayoutParams.WRAP_CONTENT;
                }
                view.setAlpha(1f);
                view.requestLayout();
            }
        });
        if (expand) view.animate().alpha(1f).setDuration(300)
                .setInterpolator(EASE_OUT).start();
        anim.start();
    }

    private void applyTheme(int index) {
        if (index == themeIndex) return;
        if (ownerInput != null) saveSettings();
        // Crossfade in place: same page, scroll and expanded state,
        // no whole-page refresh/flash. List stays expanded so the
        // user can keep comparing colors.
        rebuildWithCrossfade(() -> {
            themeIndex = index;
            prefs.edit().putInt("theme", index).apply();
        });
        toast("已切换主题色：" + THEME_NAMES[index]);
    }

    /** Position the night-mode thumb over a segment (optionally gliding). */
    private void positionNightThumb(int index, boolean animate) {
        if (nightSegContainer == null || nightSegThumb == null) return;
        int w = nightSegContainer.getWidth();
        if (w <= 0) {
            nightSegContainer.post(() -> positionNightThumb(index, animate));
            return;
        }
        int segW = (w - dp(8)) / 3;
        ViewGroup.LayoutParams p = nightSegThumb.getLayoutParams();
        if (p.width != segW) { p.width = segW; nightSegThumb.setLayoutParams(p); }
        float target = index * segW;
        nightSegThumb.animate().cancel();
        if (animate) {
            nightSegThumb.animate().translationX(target).setDuration(320)
                    .setInterpolator(EASE_OUT).start();
        } else {
            nightSegThumb.setTranslationX(target);
        }
    }

    /** Tap on 关闭/开启/自动: thumb slides + labels crossfade first
        (~320ms), then the appearance crossfade applies the change, so
        the button itself visibly transitions instead of jumping. */
    private void animateNightSelection(final int setting) {
        if (setting == nightModeSetting || nightSegAnimating) return;
        nightSegAnimating = true;
        positionNightThumb(setting, true);
        if (nightSegButtons != null) {
            final ArgbEvaluator eval = new ArgbEvaluator();
            final int[] from = new int[3];
            final int[] to = new int[3];
            for (int i = 0; i < 3; i++) {
                from[i] = nightSegButtons[i].getCurrentTextColor();
                to[i] = i == setting ? onAccent() : secondary();
            }
            ValueAnimator va = ValueAnimator.ofFloat(0f, 1f);
            va.setDuration(320);
            va.setInterpolator(EASE_OUT);
            va.addUpdateListener(a -> {
                float f = (Float) a.getAnimatedValue();
                for (int i = 0; i < 3; i++)
                    if (nightSegButtons[i] != null)
                        nightSegButtons[i].setTextColor(
                                (Integer) eval.evaluate(f, from[i], to[i]));
            });
            va.start();
        }
        View anchor = nightSegContainer != null ? nightSegContainer : rootFrame;
        anchor.postDelayed(() -> {
            nightSegAnimating = false;
            applyNightModeSetting(setting);
        }, 330);
    }

    private void applyNightModeSetting(int setting) {
        if (setting == nightModeSetting) return;
        if (ownerInput != null) saveSettings();
        nightModeSetting = setting;
        prefs.edit().putInt("nightModeSetting", setting)
                .putBoolean("nightMode", setting == 1).apply();
        boolean effective = computeNightMode();
        if (effective != nightMode) {
            rebuildWithCrossfade(() -> nightMode = effective);
        } else {
            // Only the segmented selection changed; refresh just this
            // page's controls via the same crossfade (no jump).
            rebuildWithCrossfade(null);
        }
        toast(setting == 2 ? "自动黑夜模式已开启，跟随系统"
                : setting == 1 ? "黑夜模式已开启" : "黑夜模式已关闭");
    }

    private View menuRow(String icon, String label, int iconColor, View.OnClickListener l) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(14), dp(10), dp(14), dp(10));
        row.setMinimumHeight(dp(56));
        row.setBackground(ripple(rounded(Color.TRANSPARENT, 18)));
        row.setClickable(true);
        row.setOnClickListener(l);
        pressFeedback(row);
        TextView ic = text(icon, 16, true, fgOn(iconColor));
        ic.setGravity(Gravity.CENTER);
        GradientDrawable icBg = new GradientDrawable();
        icBg.setShape(GradientDrawable.RECTANGLE);
        icBg.setColor(iconColor);
        icBg.setCornerRadius(dp(10));
        ic.setBackground(icBg);
        row.addView(ic, lpMargins(dp(36), dp(36), 0, 0, 12, 0));
        TextView lb = text(label, 16, false, label());
        lb.setSingleLine(true);
        lb.setEllipsize(android.text.TextUtils.TruncateAt.END);
        row.addView(lb, lp(0, ViewGroup.LayoutParams.WRAP_CONTENT));
        ((LinearLayout.LayoutParams) lb.getLayoutParams()).weight = 1f;
        row.addView(text("›", 20, false, tertiary()));
        row.setTag(lb);
        return row;
    }

    private LinearLayout drawerCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(18), dp(16), dp(18), dp(18));
        card.setBackground(glassSoft(24));
        card.setElevation(0);
        card.setLayoutParams(lpMargins(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 16));
        return card;
    }

    /** Flat color matching the drawer panel, for the backdrop that
        shows around the scaled main frame while the drawer is open. */
    private int drawerPanelColor() {
        if (nightMode && !isSolid()) return Color.rgb(12, 12, 18);
        if (isSolid() || nightMode) return solidCard();
        int acc = accent();
        return Color.rgb(35 + Color.red(acc) / 9,
                39 + Color.green(acc) / 9, 69 + Color.blue(acc) / 7);
    }

    /** The drawer panel's exact gradient, shared by the panel and
        the full-screen backdrop behind the main frame, so wherever
        the frame's rounded corners reveal the backdrop it is the
        same continuous surface as the drawer — no flat patch. */
    private GradientDrawable drawerPanelDrawable() {
        int acc = accent();
        int pr = 30 + Color.red(acc) / 9;
        int pg = 34 + Color.green(acc) / 9;
        int pb = 62 + Color.blue(acc) / 7;
        GradientDrawable bg = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                isSolid() || nightMode
                        ? new int[]{nightMode && !isSolid() ? Color.rgb(14,14,20) : solidCard(),
                                    nightMode && !isSolid() ? Color.rgb(10,10,16) : solidCard()}
                        : new int[]{Color.argb(252, pr + 10, pg + 10, pb + 14),
                                    Color.argb(248, pr, pg, pb)});
        bg.setShape(GradientDrawable.RECTANGLE);
        return bg;
    }

    private void buildDrawer(FrameLayout frame) {
        drawerOverlay = new FrameLayout(this);
        drawerOverlay.setVisibility(View.GONE);

        drawerScrim = new View(this);
        drawerScrim.setBackgroundColor(Color.TRANSPARENT);
        drawerScrim.setClickable(false);
        drawerScrim.setOnClickListener(v -> closeDrawer(true));
        drawerOverlay.addView(drawerScrim, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        drawerPanel = new LinearLayout(this);
        drawerPanel.setOrientation(LinearLayout.VERTICAL);
        // Subtle theme-tinted glass, near-opaque so nothing glows
        // through at the screen edges. NO perimeter stroke at all:
        // left/top/bottom sit flush against the screen and must show
        // no bright edge or corner arcs. Only the right edge gets a
        // faint hairline + soft shadow (added beside the panel below).
        int acc = accent();
        GradientDrawable panelBg = drawerPanelDrawable();
        panelBg.setCornerRadii(new float[]{0,0, dp(32),dp(32), dp(32),dp(32), 0,0});
        drawerPanel.setBackground(panelBg);
        drawerPanel.setClickable(true);

        drawerScroll = new ScrollView(this);
        drawerScroll.setVerticalScrollBarEnabled(false);
        drawerScroll.setFillViewport(true);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(20), dp(56), dp(20), dp(36));
        drawerScroll.addView(content);
        LinearLayout.LayoutParams drawerScrollLp = lp(
                ViewGroup.LayoutParams.MATCH_PARENT, 0);
        drawerScrollLp.weight = 1f;
        drawerPanel.addView(drawerScroll, drawerScrollLp);

        int panelWidth = Math.min(dp(360),
                Math.round(getResources().getDisplayMetrics().widthPixels * 0.80f));
        drawerWidthCachedPx = panelWidth;
        FrameLayout.LayoutParams panelLp = new FrameLayout.LayoutParams(
                panelWidth, ViewGroup.LayoutParams.MATCH_PARENT);
        panelLp.gravity = Gravity.START;
        drawerOverlay.addView(drawerPanel, panelLp);

        // Faint contact shade at the drawer's right edge (the main
        // frame's own soft shadow does the depth work now; a strong
        // band here just looked like a dirty stripe on the peek):
        // a whisper gradient over 16dp, following the
        // panel's slide and fading with drawer progress. This replaces
        // any hard border line with gentle depth.
        drawerEdgeShadow = new View(this);
        GradientDrawable shadowBg = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{Color.argb(20, 6, 8, 20),
                          Color.argb(8, 6, 8, 20),
                          Color.TRANSPARENT});
        shadowBg.setShape(GradientDrawable.RECTANGLE);
        drawerEdgeShadow.setBackground(shadowBg);
        drawerEdgeShadow.setAlpha(0f);
        FrameLayout.LayoutParams shadowLp = new FrameLayout.LayoutParams(
                dp(16), ViewGroup.LayoutParams.MATCH_PARENT);
        shadowLp.gravity = Gravity.START;
        shadowLp.leftMargin = panelWidth - dp(2);
        drawerOverlay.addView(drawerEdgeShadow, shadowLp);

        // Right-edge hairline ONLY (never left/top/bottom): 1dp wide,
        // low-alpha white+accent blend, fading out at both ends so it
        // dies into the rounded corners instead of tracing them.
        final int lineColor = isLight()
                ? Color.argb(38, 60, 64, 78)
                : Color.argb(40,
                        (255 + Color.red(acc)) / 2,
                        (255 + Color.green(acc)) / 2,
                        (255 + Color.blue(acc)) / 2);
        drawerEdgeLine = new View(this) {
            private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            private int shaderHeight = -1;
            @Override protected void onDraw(Canvas canvas) {
                int h = getHeight();
                if (h <= 0) return;
                if (h != shaderHeight) {
                    shaderHeight = h;
                    float fade = Math.min(0.08f, dp(36) / (float) h);
                    linePaint.setShader(new LinearGradient(0, 0, 0, h,
                            new int[]{Color.TRANSPARENT, lineColor, lineColor,
                                      Color.TRANSPARENT},
                            new float[]{0f, fade, 1f - fade, 1f},
                            Shader.TileMode.CLAMP));
                }
                canvas.drawRect(0, 0, getWidth(), h, linePaint);
            }
        };
        drawerEdgeLine.setAlpha(0f);
        FrameLayout.LayoutParams lineLp = new FrameLayout.LayoutParams(
                Math.max(1, dp(1)), ViewGroup.LayoutParams.MATCH_PARENT);
        lineLp.gravity = Gravity.START;
        lineLp.leftMargin = panelWidth - Math.max(1, dp(1));
        drawerOverlay.addView(drawerEdgeLine, lineLp);

        // Profile header
        LinearLayout profile = new LinearLayout(this);
        profile.setOrientation(LinearLayout.HORIZONTAL);
        profile.setGravity(Gravity.CENTER_VERTICAL);
        TextView avatar = text("Y", 26, true, onAccent());
        avatar.setGravity(Gravity.CENTER);
        GradientDrawable avBg = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{accent(), accentAlpha(190)});
        avBg.setShape(GradientDrawable.OVAL);
        avatar.setBackground(avBg);
        profile.addView(avatar, lpMargins(dp(60), dp(60), 0, 0, 14, 0));
        LinearLayout profileText = new LinearLayout(this);
        profileText.setOrientation(LinearLayout.VERTICAL);
        drawerAccountName = text(prefs.getString("owner", ""), 19, true, label());
        profileText.addView(drawerAccountName);
        profileText.addView(spacer(4));
        drawerAccountSub = text(accountSubtitle(), 12, false, secondary());
        profileText.addView(drawerAccountSub);
        profile.addView(profileText, lp(0, ViewGroup.LayoutParams.WRAP_CONTENT));
        ((LinearLayout.LayoutParams) profileText.getLayoutParams()).weight = 1f;
        content.addView(profile);
        content.addView(spacer(22));

        // Menu list
        LinearLayout menu = drawerCard();
        menu.setPadding(dp(6), dp(6), dp(6), dp(6));
        View ledgerRow = menuRow("☰", "多账本 · " + currentLedgerName(),
                Color.rgb(255, 159, 10), v -> showPage(3));
        drawerLedgerLabel = (TextView) ledgerRow.getTag();
        menu.addView(ledgerRow);
        menu.addView(menuRow("⇅", "账户与同步", Color.rgb(90, 140, 255), v -> showPage(1)));
        menu.addView(menuRow("⚙", "设置 · 关于", Color.rgb(142, 142, 147), v -> showPage(2)));
        content.addView(menu);

        sidebarTotalView = null;

        frame.addView(drawerOverlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }
}
