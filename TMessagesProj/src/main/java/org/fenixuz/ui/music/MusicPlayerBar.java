package org.fenixuz.ui.music;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.MediaController;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.Utilities;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.LayoutHelper;

/** Bottom control strip of the music tab: cover, titles, seek bar and transport buttons. */
public class MusicPlayerBar extends LinearLayout implements Theme.Colorable, NotificationCenter.NotificationCenterDelegate {

    public interface Delegate {
        void onStopRequested();
    }

    private Delegate delegate;

    private final int currentAccount;
    private final GradientDrawable backgroundDrawable;
    private final ImageView coverView;
    private final TextView titleView;
    private final TextView artistView;
    private final TextView elapsedView;
    private final TextView totalView;
    private final SeekTrack trackView;
    private final ImageView prevButton;
    private final ImageView playButton;
    private final ImageView nextButton;
    private final ImageView closeButton;

    private MessageObject boundMessage;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            updateProgress();
            if (isPlayingNow()) {
                postDelayed(this, 500);
            }
        }
    };

    public MusicPlayerBar(Context context, int account) {
        super(context);
        currentAccount = account;
        setOrientation(VERTICAL);
        setClickable(true);

        backgroundDrawable = new GradientDrawable();
        backgroundDrawable.setCornerRadius(AndroidUtilities.dp(18));
        setBackground(backgroundDrawable);

        LinearLayout row = new LinearLayout(context);
        row.setOrientation(HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(AndroidUtilities.dp(10), AndroidUtilities.dp(7), AndroidUtilities.dp(4), 0);
        addView(row, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));

        coverView = new ImageView(context);
        coverView.setScaleType(ImageView.ScaleType.CENTER_CROP);
        GradientDrawable coverBg = new GradientDrawable();
        coverBg.setCornerRadius(AndroidUtilities.dp(8));
        coverView.setBackground(coverBg);
        coverView.setClipToOutline(true);
        row.addView(coverView, LayoutHelper.createLinear(AndroidUtilities.dp(40), AndroidUtilities.dp(40)));

        LinearLayout texts = new LinearLayout(context);
        texts.setOrientation(VERTICAL);
        LinearLayout.LayoutParams textsLp = LayoutHelper.createLinear(0, LayoutHelper.WRAP_CONTENT, 1f);
        textsLp.setMargins(AndroidUtilities.dp(10), 0, AndroidUtilities.dp(4), 0);
        row.addView(texts, textsLp);

        titleView = new TextView(context);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13.5f);
        titleView.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        titleView.setSingleLine(true);
        titleView.setEllipsize(TextUtils.TruncateAt.END);
        texts.addView(titleView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));

        artistView = new TextView(context);
        artistView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 11.5f);
        artistView.setSingleLine(true);
        artistView.setEllipsize(TextUtils.TruncateAt.END);
        texts.addView(artistView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));

        prevButton = addButton(row, R.drawable.ic_action_previous, v -> MediaController.getInstance().playPreviousMessage());
        playButton = addButton(row, R.drawable.ic_action_play, v -> togglePlay());
        nextButton = addButton(row, R.drawable.ic_action_next, v -> MediaController.getInstance().playNextMessage());

        LinearLayout second = new LinearLayout(context);
        second.setOrientation(HORIZONTAL);
        second.setGravity(Gravity.CENTER_VERTICAL);
        second.setPadding(AndroidUtilities.dp(10), 0, AndroidUtilities.dp(4), AndroidUtilities.dp(5));
        addView(second, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));

        elapsedView = new TextView(context);
        elapsedView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 10f);
        second.addView(elapsedView, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT));

        trackView = new SeekTrack(context);
        LinearLayout.LayoutParams trackLp = LayoutHelper.createLinear(0, AndroidUtilities.dp(20), 1f);
        trackLp.setMargins(AndroidUtilities.dp(8), 0, AndroidUtilities.dp(8), 0);
        second.addView(trackView, trackLp);

        totalView = new TextView(context);
        totalView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 10f);
        second.addView(totalView, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT));

        closeButton = new ImageView(context);
        closeButton.setImageDrawable(ApplicationLoader.applicationContext.getDrawable(R.drawable.miniplayer_close));
        closeButton.setPadding(AndroidUtilities.dp(4), AndroidUtilities.dp(4), AndroidUtilities.dp(4), AndroidUtilities.dp(4));
        closeButton.setBackground(Theme.getSelectorDrawable(false));
        closeButton.setOnClickListener(v -> {
            if (delegate != null) {
                delegate.onStopRequested();
            }
        });
        LinearLayout.LayoutParams closeLp = LayoutHelper.createLinear(AndroidUtilities.dp(24), AndroidUtilities.dp(24));
        closeLp.leftMargin = AndroidUtilities.dp(4);
        second.addView(closeButton, closeLp);

        updateColors();
    }

    private ImageView addButton(LinearLayout parent, int icon, OnClickListener listener) {
        ImageView view = new ImageView(parent.getContext());
        view.setImageDrawable(ApplicationLoader.applicationContext.getDrawable(icon));
        view.setPadding(AndroidUtilities.dp(8), AndroidUtilities.dp(8), AndroidUtilities.dp(8), AndroidUtilities.dp(8));
        view.setBackground(Theme.getSelectorDrawable(false));
        view.setOnClickListener(listener);
        parent.addView(view, LayoutHelper.createLinear(AndroidUtilities.dp(40), AndroidUtilities.dp(40)));
        return view;
    }

    public void setDelegate(Delegate value) {
        delegate = value;
    }

    public void setBottomMargin(int px) {
        if (getLayoutParams() instanceof MarginLayoutParams && ((MarginLayoutParams) getLayoutParams()).bottomMargin != px) {
            ((MarginLayoutParams) getLayoutParams()).bottomMargin = px;
            requestLayout();
        }
    }

    private boolean isPlayingNow() {
        return MediaController.getInstance().getPlayingMessageObject() != null
            && !MediaController.getInstance().isMessagePaused();
    }

    private void togglePlay() {
        MessageObject playing = MediaController.getInstance().getPlayingMessageObject();
        if (playing == null) {
            return;
        }
        if (MediaController.getInstance().isMessagePaused()) {
            MediaController.getInstance().playMessage(playing);
        } else {
            MediaController.getInstance().pauseMessage(playing);
        }
        boundMessage = null;
        bind();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        NotificationCenter.getInstance(currentAccount).addObserver(this, NotificationCenter.messagePlayingDidStart);
        NotificationCenter.getInstance(currentAccount).addObserver(this, NotificationCenter.messagePlayingPlayStateChanged);
        NotificationCenter.getInstance(currentAccount).addObserver(this, NotificationCenter.messagePlayingDidReset);
        NotificationCenter.getInstance(currentAccount).addObserver(this, NotificationCenter.messagePlayingDidSeek);
        bind();
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        NotificationCenter.getInstance(currentAccount).removeObserver(this, NotificationCenter.messagePlayingDidStart);
        NotificationCenter.getInstance(currentAccount).removeObserver(this, NotificationCenter.messagePlayingPlayStateChanged);
        NotificationCenter.getInstance(currentAccount).removeObserver(this, NotificationCenter.messagePlayingDidReset);
        NotificationCenter.getInstance(currentAccount).removeObserver(this, NotificationCenter.messagePlayingDidSeek);
        removeCallbacks(tick);
    }

    @Override
    public void didReceivedNotification(int id, int account, Object... args) {
        if (account != currentAccount && account != -1) {
            return;
        }
        if (id == NotificationCenter.messagePlayingDidStart
            || id == NotificationCenter.messagePlayingPlayStateChanged
            || id == NotificationCenter.messagePlayingDidReset) {
            boundMessage = null;
            bind();
        } else if (id == NotificationCenter.messagePlayingDidSeek) {
            updateProgress();
        }
    }

    public void bind() {
        MessageObject playing = MediaController.getInstance().getPlayingMessageObject();
        if (playing != boundMessage) {
            boundMessage = playing;
            if (playing == null) {
                titleView.setText("");
                artistView.setText("");
                coverView.setImageDrawable(null);
            } else {
                String title = playing.getMusicTitle();
                titleView.setText(title == null ? "" : AndroidUtilities.replaceTags(title));
                String author = playing.getMusicAuthor();
                author = author == null ? "" : AndroidUtilities.replaceTags(author).toString();
                artistView.setText(author);
                artistView.setVisibility(author.isEmpty() ? GONE : VISIBLE);
                coverView.setImageBitmap(playing.audioCover);
                coverView.setVisibility(playing.audioCover == null ? INVISIBLE : VISIBLE);
            }
            boolean playingNow = isPlayingNow();
            playButton.setImageDrawable(ApplicationLoader.applicationContext.getDrawable(
                playingNow ? R.drawable.ic_action_pause : R.drawable.ic_action_play));
            applyIconTints();
        }
        setVisibility(playing == null ? GONE : VISIBLE);
        updateProgress();
        updateTick();
    }

    private void updateProgress() {
        MessageObject playing = MediaController.getInstance().getPlayingMessageObject();
        if (playing == null) {
            trackView.setProgress(0f);
            elapsedView.setText("0:00");
            totalView.setText("0:00");
            return;
        }
        long duration = MediaController.getInstance().getDuration();
        if (duration <= 0) {
            duration = (long) attributeDurationSeconds(playing) * 1000;
        }
        long position = MediaController.getInstance().getProgressMs(playing);
        if (position < 0) {
            position = 0;
        }
        if (!trackView.isDragging()) {
            trackView.setProgress(duration > 0 ? Utilities.clamp01((float) position / duration) : 0f);
        }
        elapsedView.setText(AndroidUtilities.formatDuration((int) (position / 1000), false));
        totalView.setText(AndroidUtilities.formatDuration((int) (duration / 1000), false));
    }

    private static double attributeDurationSeconds(MessageObject messageObject) {
        try {
            TLRPC.Document document = messageObject.getDocument();
            if (document == null) {
                return 0;
            }
            for (int a = 0; a < document.attributes.size(); a++) {
                TLRPC.DocumentAttribute attribute = document.attributes.get(a);
                if (attribute instanceof TLRPC.TL_documentAttributeAudio) {
                    return attribute.duration;
                }
            }
        } catch (Exception ignore) {
        }
        return 0;
    }

    private void updateTick() {
        removeCallbacks(tick);
        if (isPlayingNow() && getVisibility() == VISIBLE) {
            postDelayed(tick, 500);
        }
    }

    public void seekTo(float progress) {
        MessageObject playing = MediaController.getInstance().getPlayingMessageObject();
        if (playing == null) {
            return;
        }
        MediaController.getInstance().seekToProgress(playing, Utilities.clamp01(progress));
        updateProgress();
    }

    @Override
    public void updateColors() {
        backgroundDrawable.setColor(Theme.getColor(Theme.key_windowBackgroundWhite));
        titleView.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
        artistView.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteHintText));
        elapsedView.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteHintText));
        totalView.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteHintText));
        applyIconTints();
        trackView.invalidate();
    }

    private void applyIconTints() {
        playButton.setColorFilter(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
        prevButton.setColorFilter(Theme.getColor(Theme.key_windowBackgroundWhiteGrayIcon));
        nextButton.setColorFilter(Theme.getColor(Theme.key_windowBackgroundWhiteGrayIcon));
        closeButton.setColorFilter(Theme.getColor(Theme.key_windowBackgroundWhiteGrayIcon));
    }

    private class SeekTrack extends View {
        private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint activePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint thumbPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private float progress;
        private boolean dragging;

        SeekTrack(Context context) {
            super(context);
            trackPaint.setStrokeCap(Paint.Cap.ROUND);
            activePaint.setStrokeCap(Paint.Cap.ROUND);
        }

        void setProgress(float value) {
            if (progress != value) {
                progress = value;
                invalidate();
            }
        }

        boolean isDragging() {
            return dragging;
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            float width = getWidth();
            if (width <= 0) {
                return false;
            }
            float value = Utilities.clamp01(event.getX() / width);
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    dragging = true;
                    if (getParent() != null) {
                        ((ViewGroup) getParent()).requestDisallowInterceptTouchEvent(true);
                    }
                    progress = value;
                    invalidate();
                    break;
                case MotionEvent.ACTION_MOVE:
                    progress = value;
                    invalidate();
                    break;
                case MotionEvent.ACTION_UP:
                    dragging = false;
                    seekTo(value);
                    break;
                case MotionEvent.ACTION_CANCEL:
                    dragging = false;
                    invalidate();
                    break;
            }
            return true;
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float thickness = AndroidUtilities.dp(3f);
            float y = getHeight() / 2f;
            float left = thickness / 2f;
            float right = getWidth() - thickness / 2f;
            int accent = Theme.getColor(Theme.key_featuredStickers_addButton);
            trackPaint.setStrokeWidth(thickness);
            trackPaint.setColor(Color.argb(90,
                Color.red(Theme.getColor(Theme.key_windowBackgroundWhiteGrayIcon)),
                Color.green(Theme.getColor(Theme.key_windowBackgroundWhiteGrayIcon)),
                Color.blue(Theme.getColor(Theme.key_windowBackgroundWhiteGrayIcon))));
            canvas.drawLine(left, y, right, y, trackPaint);
            float x = left + (right - left) * progress;
            activePaint.setStrokeWidth(thickness);
            activePaint.setColor(accent);
            if (x > left) {
                canvas.drawLine(left, y, x, y, activePaint);
            }
            thumbPaint.setColor(accent);
            canvas.drawCircle(x, y, dragging ? AndroidUtilities.dp(6f) : AndroidUtilities.dp(4.5f), thumbPaint);
        }
    }
}
