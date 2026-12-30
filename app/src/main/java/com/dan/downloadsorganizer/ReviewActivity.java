package com.dan.downloadsorganizer;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.format.DateFormat;
import android.text.format.Formatter;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.AccelerateInterpolator;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Card-deck reviewer for undecided Useful files with swipe and button actions. */
public class ReviewActivity extends Activity {

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final List<ReviewEngine.ReviewItem> queue = new ArrayList<>();
    private final Runnable hideSnackbar = () -> findViewById(R.id.reviewSnackbar)
            .setVisibility(View.GONE);

    private FrameLayout deckContainer;
    private View emptyState;
    private TextView tvReviewProgress;
    private Button btnDelete;
    private Button btnProtect;
    private Button btnKeep;
    private LinearLayout snackbar;
    private TextView tvSnackbarMessage;
    private Button btnSnackbarUndo;
    private View currentCard;
    private TrashEntry snackbarEntry;
    private boolean animating = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_review);

        Ui.applyInsets(findViewById(R.id.root));
        ImageButton back = findViewById(R.id.btnReviewBack);
        tvReviewProgress = findViewById(R.id.tvReviewProgress);
        deckContainer = findViewById(R.id.deckContainer);
        emptyState = findViewById(R.id.emptyState);
        btnDelete = findViewById(R.id.btnReviewDelete);
        btnProtect = findViewById(R.id.btnReviewProtect);
        btnKeep = findViewById(R.id.btnReviewKeep);
        snackbar = findViewById(R.id.reviewSnackbar);
        tvSnackbarMessage = findViewById(R.id.tvSnackbarMessage);
        btnSnackbarUndo = findViewById(R.id.btnSnackbarUndo);

        back.setOnClickListener(v -> finish());
        btnDelete.setOnClickListener(v -> commitTop(SwipeDecider.Action.DELETE));
        btnProtect.setOnClickListener(v -> commitTop(SwipeDecider.Action.PROTECT));
        btnKeep.setOnClickListener(v -> commitTop(SwipeDecider.Action.KEEP));
        btnSnackbarUndo.setOnClickListener(v -> undoDelete());

        loadReview();
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    private void loadReview() {
        OrganizerRuntime.scanUseful(this, items -> {
            if (isFinishing() || isDestroyed()) {
                return;
            }
            queue.clear();
            queue.addAll(items);
            animating = false;
            showNext();
        });
    }

    private void showNext() {
        deckContainer.removeAllViews();
        currentCard = null;
        if (queue.isEmpty()) {
            emptyState.setVisibility(View.VISIBLE);
            tvReviewProgress.setText(getString(R.string.review_progress, 0));
            setButtonsEnabled(false);
            return;
        }
        emptyState.setVisibility(View.GONE);
        setButtonsEnabled(true);
        tvReviewProgress.setText(getString(R.string.review_progress, queue.size()));

        if (queue.size() > 1) {
            View behind = createCard(queue.get(1));
            clearIds(behind);
            behind.setScaleX(0.94f);
            behind.setScaleY(0.94f);
            behind.setAlpha(0.55f);
            behind.setClickable(false);
            behind.setFocusable(false);
            deckContainer.addView(behind);
        }
        currentCard = createCard(queue.get(0));
        deckContainer.addView(currentCard);
        attachDrag(currentCard);
    }

    private static void clearIds(View view) {
        view.setId(View.NO_ID);
        if (view instanceof android.view.ViewGroup) {
            android.view.ViewGroup group = (android.view.ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                clearIds(group.getChildAt(i));
            }
        }
    }

    private View createCard(ReviewEngine.ReviewItem item) {
        View card = LayoutInflater.from(this)
                .inflate(R.layout.view_review_card, deckContainer, false);
        TextView name = card.findViewById(R.id.tvCardName);
        TextView path = card.findViewById(R.id.tvCardRelativePath);
        TextView meta = card.findViewById(R.id.tvCardMeta);
        TextView ai = card.findViewById(R.id.tvCardAi);

        name.setText(item.name);
        path.setText(getString(R.string.review_card_path, item.relativePath));
        String size = Formatter.formatShortFileSize(this, item.size);
        String date = DateFormat.getDateFormat(this).format(new Date(item.lastModified));
        meta.setText(String.format(Locale.US, "%s  •  %s", size, date));

        UsefulClassifier.Prediction prediction =
                OrganizerRuntime.classifyFile(this, item.name, item.size);
        if (prediction.label != null) {
            ai.setText(getString(R.string.review_card_ai, prediction.label));
            ai.setVisibility(View.VISIBLE);
        } else {
            ai.setVisibility(View.GONE);
        }
        return card;
    }

    @SuppressLint("ClickableViewAccessibility")
    private void attachDrag(View card) {
        card.setOnTouchListener(new View.OnTouchListener() {
            float downX;
            float downY;
            boolean dragging;

            @Override
            public boolean onTouch(View v, MotionEvent event) {
                if (animating) {
                    return true;
                }
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        downX = event.getRawX();
                        downY = event.getRawY();
                        dragging = true;
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        if (!dragging) {
                            return true;
                        }
                        float moveDx = event.getRawX() - downX;
                        float moveDy = event.getRawY() - downY;
                        float width = Math.max(1f, v.getWidth());
                        v.setTranslationX(moveDx);
                        v.setTranslationY(moveDy);
                        v.setRotation(moveDx / width * 12f);
                        showDragOverlays(v, moveDx, moveDy, width, Math.max(1f, v.getHeight()));
                        return true;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        dragging = false;
                        float upDx = event.getRawX() - downX;
                        float upDy = event.getRawY() - downY;
                        SwipeDecider.Action action = event.getActionMasked() == MotionEvent.ACTION_UP
                                ? SwipeDecider.decide(upDx, upDy, v.getWidth(), v.getHeight())
                                : null;
                        if (action != null) {
                            commit(action, v);
                        } else {
                            resetCard(v);
                        }
                        return true;
                    default:
                        return false;
                }
            }
        });
    }

    private void showDragOverlays(View card, float dx, float dy, float width, float height) {
        float hThreshold = width * 0.28f;
        float vThreshold = height * 0.25f;
        float keep = clamp(dx / hThreshold);
        float delete = clamp(-dx / hThreshold);
        float protect = clamp(-dy / vThreshold);

        View keepOverlay = card.findViewById(R.id.overlayKeep);
        View deleteOverlay = card.findViewById(R.id.overlayDelete);
        View protectOverlay = card.findViewById(R.id.overlayProtect);

        keepOverlay.setAlpha(keep > delete && keep > protect ? keep : 0f);
        deleteOverlay.setAlpha(delete > keep && delete > protect ? delete : 0f);
        protectOverlay.setAlpha(protect > keep && protect > delete ? protect : 0f);
    }

    private void resetCard(View card) {
        card.animate()
                .translationX(0f)
                .translationY(0f)
                .rotation(0f)
                .setDuration(160)
                .withEndAction(() -> {
                    zeroOverlays(card);
                    card.setTranslationX(0f);
                    card.setTranslationY(0f);
                    card.setRotation(0f);
                })
                .start();
        View keepOverlay = card.findViewById(R.id.overlayKeep);
        View deleteOverlay = card.findViewById(R.id.overlayDelete);
        View protectOverlay = card.findViewById(R.id.overlayProtect);
        keepOverlay.animate().alpha(0f).setDuration(120).start();
        deleteOverlay.animate().alpha(0f).setDuration(120).start();
        protectOverlay.animate().alpha(0f).setDuration(120).start();
    }

    private static void zeroOverlays(View card) {
        card.findViewById(R.id.overlayKeep).setAlpha(0f);
        card.findViewById(R.id.overlayDelete).setAlpha(0f);
        card.findViewById(R.id.overlayProtect).setAlpha(0f);
    }

    private static float clamp(float value) {
        return Math.max(0f, Math.min(1f, value));
    }

    private void commitTop(SwipeDecider.Action action) {
        if (animating || currentCard == null || queue.isEmpty()) {
            return;
        }
        commit(action, currentCard);
    }

    private void commit(SwipeDecider.Action action, View card) {
        if (animating || queue.isEmpty()) {
            return;
        }
        ReviewEngine.ReviewItem item = queue.get(0);
        if (action == SwipeDecider.Action.KEEP) {
            OrganizerRuntime.markKept(this, item.file.getAbsolutePath());
            animateOut(card, action, () -> finishAction(null));
            return;
        }
        if (action == SwipeDecider.Action.PROTECT) {
            OrganizerRuntime.markProtected(this, item.file.getAbsolutePath());
            animateOut(card, action, () -> finishAction(null));
            return;
        }
        animating = true;
        setButtonsEnabled(false);
        OrganizerRuntime.moveToTrash(this, item.file, entry -> {
            if (isFinishing() || isDestroyed()) {
                return;
            }
            if (entry == null) {
                animating = false;
                setButtonsEnabled(true);
                resetCard(card);
                Toast.makeText(this, R.string.review_action_failed, Toast.LENGTH_SHORT).show();
                return;
            }
            animateOut(card, action, () -> finishAction(entry));
        });
    }

    private void animateOut(View card, SwipeDecider.Action action, Runnable done) {
        animating = true;
        setButtonsEnabled(false);
        float width = Math.max(1f, card.getWidth());
        float height = Math.max(1f, card.getHeight());
        float targetX = 0f;
        float targetY = 0f;
        float targetRotation = 0f;
        if (action == SwipeDecider.Action.KEEP) {
            targetX = width * 1.4f;
            targetRotation = 18f;
        } else if (action == SwipeDecider.Action.DELETE) {
            targetX = -width * 1.4f;
            targetRotation = -18f;
        } else {
            targetY = -height * 1.4f;
        }
        final float tx = targetX;
        final float ty = targetY;
        final float rot = targetRotation;
        card.setEnabled(false);
        card.animate()
                .translationX(tx)
                .translationY(ty)
                .rotation(rot)
                .alpha(0f)
                .setDuration(180)
                .setInterpolator(new AccelerateInterpolator())
                .withEndAction(done)
                .start();
    }

    private void finishAction(TrashEntry deleted) {
        if (isFinishing() || isDestroyed()) {
            return;
        }
        if (!queue.isEmpty()) {
            queue.remove(0);
        }
        animating = false;
        showNext();
        if (deleted != null) {
            showDeleteSnackbar(deleted);
        }
    }

    private void showDeleteSnackbar(TrashEntry entry) {
        handler.removeCallbacks(hideSnackbar);
        snackbarEntry = entry;
        tvSnackbarMessage.setText(R.string.review_deleted_message);
        snackbar.setVisibility(View.VISIBLE);
        handler.postDelayed(hideSnackbar, 6000L);
    }

    private void undoDelete() {
        if (snackbarEntry == null) {
            return;
        }
        final TrashEntry entry = snackbarEntry;
        snackbarEntry = null;
        handler.removeCallbacks(hideSnackbar);
        snackbar.setVisibility(View.GONE);
        OrganizerRuntime.restoreTrash(this, entry, result -> {
            if (isFinishing() || isDestroyed()) {
                return;
            }
            if (result.success()) {
                Toast.makeText(this, R.string.review_restored_message, Toast.LENGTH_SHORT).show();
                loadReview();
            } else {
                Toast.makeText(this, R.string.trash_restore_failed, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void setButtonsEnabled(boolean enabled) {
        Ui.setEnabledAlpha(btnDelete, enabled);
        Ui.setEnabledAlpha(btnProtect, enabled);
        Ui.setEnabledAlpha(btnKeep, enabled);
    }
}
