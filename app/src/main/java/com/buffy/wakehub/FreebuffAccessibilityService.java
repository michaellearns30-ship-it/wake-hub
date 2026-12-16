package com.buffy.wakehub;

import android.accessibilityservice.AccessibilityService;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Rect;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;

import com.buffy.wakehub.core.FreebuffPlan;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * Free helper that types wake words into an app's message box and taps Send.
 * It only reads the screen of the AI app packages listed in its config, and
 * only runs when a wake asks it to send words. No root and no paid plugin.
 */
public class FreebuffAccessibilityService extends AccessibilityService {
    private static final long FIND_FIELD_MS = 10000L;
    private static final long POLL_MS = 300L;
    private static final long WAIT_MS = 22000L;

    private static final int PHASE_FIND_FIELD = 0;
    private static final int PHASE_VERIFY_SET = 1;
    private static final int PHASE_PASTE = 2;
    private static final int PHASE_VERIFY_PASTE = 3;
    private static final int PHASE_SEND = 4;
    private static final int PHASE_VERIFY_SEND = 5;

    private static volatile FreebuffAccessibilityService instance;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private SendJob currentJob;

    public static final class Delivery {
        public final boolean ok;
        public final String message;

        Delivery(boolean ok, String message) {
            this.ok = ok;
            this.message = message;
        }
    }

    private interface JobDone {
        void done(Delivery delivery);
    }

    public static boolean isConnected() {
        return instance != null;
    }

    /**
     * Called from a wake worker thread. Returns after the helper types and taps
     * Send, or after a clear failure. Never throws. Keeps the app open.
     */
    public static Delivery deliver(String packageName, String words) {
        return deliverInternal(packageName, words, "Freebuff", false);
    }

    /**
     * Team wake route for an app with no share-to-chat route. It types, taps
     * Send, then presses Home to close the app. Never throws.
     */
    public static Delivery deliverTeam(String packageName, String words, String appLabel) {
        String label = appLabel == null || appLabel.trim().isEmpty() ? packageName : appLabel.trim();
        return deliverInternal(packageName, words, label, true);
    }

    private static Delivery deliverInternal(String packageName, String words, String label, boolean closeAfter) {
        String pkg = FreebuffPlan.clean(packageName);
        if (pkg.isEmpty()) pkg = FreebuffPlan.PACKAGE;
        final String text = FreebuffPlan.clean(words);
        if (text.isEmpty()) return new Delivery(false, "No words to send.");

        final FreebuffAccessibilityService service = instance;
        if (service == null) {
            return new Delivery(false, "Turn on the Wake Hub helper in Accessibility settings.");
        }

        final CountDownLatch done = new CountDownLatch(1);
        final Delivery[] result = new Delivery[1];
        final String finalPkg = pkg;
        final String finalLabel = label;
        final boolean finalClose = closeAfter;
        boolean posted = service.handler.post(() -> {
            if (service.currentJob != null) {
                result[0] = new Delivery(false, "The Wake Hub helper is busy. Try again.");
                done.countDown();
                return;
            }
            SendJob job = service.new SendJob(finalPkg, finalLabel, text, finalClose, delivery -> {
                result[0] = delivery;
                done.countDown();
            });
            service.currentJob = job;
            job.start();
        });
        if (!posted) {
            return new Delivery(false, "The Wake Hub helper is not ready. Try again.");
        }
        try {
            if (!done.await(WAIT_MS, TimeUnit.MILLISECONDS)) {
                service.handler.post(() -> service.cancelJob("The app did not answer in time. Try again."));
                return new Delivery(false, "The app did not answer in time. Try again.");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new Delivery(false, "The wake was stopped before the app answered.");
        }
        return result[0] != null
                ? result[0]
                : new Delivery(false, "The Wake Hub helper did not answer. Try again.");
    }

    private void cancelJob(String reason) {
        SendJob job = currentJob;
        if (job != null) job.finish(false, reason);
    }

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        instance = this;
    }

    @Override
    public void onDestroy() {
        cancelJob("The Wake Hub helper turned off.");
        handler.removeCallbacksAndMessages(null);
        if (instance == this) instance = null;
        super.onDestroy();
    }

    @Override
    public void onInterrupt() {
        // Nothing to stop here. A send job ends on its own or on service destroy.
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        // The helper works only when a wake starts a job. It does not watch events.
    }

    private static final class Candidate {
        final AccessibilityNodeInfo node;
        final int score;

        Candidate(AccessibilityNodeInfo node, int score) {
            this.node = node;
            this.score = score;
        }
    }

    private final class SendJob {
        final String pkg;
        final String label;
        final String words;
        final boolean closeAfter;
        final JobDone done;
        final long deadline;
        int phase = PHASE_FIND_FIELD;
        int sendAttempt = 0;
        boolean finished = false;

        SendJob(String pkg, String label, String words, boolean closeAfter, JobDone done) {
            this.pkg = pkg;
            this.label = label;
            this.words = words;
            this.closeAfter = closeAfter;
            this.done = done;
            this.deadline = SystemClock.uptimeMillis() + FIND_FIELD_MS;
        }

        void start() {
            handler.post(this::run);
        }

        void finish(boolean ok, String message) {
            if (finished) return;
            finished = true;
            if (currentJob == this) currentJob = null;
            handler.removeCallbacksAndMessages(this);
            if (closeAfter) {
                try {
                    performGlobalAction(GLOBAL_ACTION_HOME);
                } catch (RuntimeException ignored) {
                    // Closing the app is best effort; the send result still counts.
                }
            }
            done.done(new Delivery(ok, message));
        }

        void later(long ms) {
            if (finished) return;
            handler.postDelayed(this::run, ms);
        }

        void run() {
            if (finished) return;
            try {
                switch (phase) {
                    case PHASE_FIND_FIELD:
                        stepFindField();
                        break;
                    case PHASE_VERIFY_SET:
                        stepVerifySet();
                        break;
                    case PHASE_PASTE:
                        stepPaste();
                        break;
                    case PHASE_VERIFY_PASTE:
                        stepVerifyPaste();
                        break;
                    case PHASE_SEND:
                        stepSend();
                        break;
                    case PHASE_VERIFY_SEND:
                        stepVerifySend();
                        break;
                    default:
                        finish(false, "The Freebuff helper hit an unknown step.");
                        break;
                }
            } catch (RuntimeException e) {
                finish(false, "The Freebuff helper hit an error: " + shortError(e));
            }
        }

        void stepFindField() {
            AccessibilityNodeInfo field = findEditable(pkg);
            if (field == null) {
                if (SystemClock.uptimeMillis() >= deadline) {
                    finish(false, "Could not find the " + label + " text box. Open " + label + " and check its message box.");
                    return;
                }
                later(POLL_MS);
                return;
            }
            field.performAction(AccessibilityNodeInfo.ACTION_FOCUS);
            setText(field, words);
            phase = PHASE_VERIFY_SET;
            later(500L);
        }

        void stepVerifySet() {
            AccessibilityNodeInfo field = findEditable(pkg);
            if (field != null && containsWords(textOf(field), words)) {
                phase = PHASE_SEND;
                sendAttempt = 0;
                later(250L);
                return;
            }
            phase = PHASE_PASTE;
            later(80L);
        }

        void stepPaste() {
            AccessibilityNodeInfo field = findEditable(pkg);
            if (field == null) {
                finish(false, "The " + label + " text box closed before the words went in.");
                return;
            }
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) {
                try {
                    cm.setPrimaryClip(ClipData.newPlainText("Wake Hub", words));
                } catch (Exception ignored) {
                    // Paste can still fail; the next step reports it.
                }
            }
            field.performAction(AccessibilityNodeInfo.ACTION_FOCUS);
            field.performAction(AccessibilityNodeInfo.ACTION_PASTE);
            phase = PHASE_VERIFY_PASTE;
            later(600L);
        }

        void stepVerifyPaste() {
            AccessibilityNodeInfo field = findEditable(pkg);
            if (field != null && containsWords(textOf(field), words)) {
                phase = PHASE_SEND;
                sendAttempt = 0;
                later(250L);
                return;
            }
            finish(false, "Found the " + label + " text box, but could not type the words.");
        }

        void stepSend() {
            AccessibilityNodeInfo field = findEditable(pkg);
            if (sendAttempt == 0) {
                if (field == null) {
                    finish(false, "The " + label + " text box closed before Send.");
                    return;
                }
                Candidate button = bestSendButton(pkg, field);
                if (button != null && button.node.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                    phase = PHASE_VERIFY_SEND;
                    later(900L);
                    return;
                }
                sendAttempt = 1;
                later(150L);
                return;
            }
            if (sendAttempt == 1) {
                if (Build.VERSION.SDK_INT >= 30 && field != null) {
                    field.performAction(AccessibilityNodeInfo.ACTION_FOCUS);
                    boolean entered = field.performAction(
                            AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.getId());
                    if (entered) {
                        phase = PHASE_VERIFY_SEND;
                        later(900L);
                        return;
                    }
                }
                sendAttempt = 2;
                later(150L);
                return;
            }
            // Last try: a clickable control on the same row to the right of the box.
            if (field != null) {
                AccessibilityNodeInfo near = nearestRightClickable(pkg, field);
                if (near != null && near.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                    phase = PHASE_VERIFY_SEND;
                    later(900L);
                    return;
                }
            }
            finish(false, "Typed the words, but could not find the Send button in " + label + ".");
        }

        void stepVerifySend() {
            AccessibilityNodeInfo field = findEditable(pkg);
            if (field == null || !containsWords(textOf(field), words)) {
                finish(true, FreebuffPlan.sentText(words));
                return;
            }
            sendAttempt++;
            if (sendAttempt >= 3) {
                finish(false, "Tapped Send, but the words are still in the " + label + " box. Check " + label + ".");
                return;
            }
            phase = PHASE_SEND;
            later(300L);
        }
    }

    private AccessibilityNodeInfo findEditable(String pkg) {
        List<AccessibilityNodeInfo> roots = rootsFor(pkg);
        AccessibilityNodeInfo best = null;
        long bestArea = -1;
        int bestBottom = -1;
        for (AccessibilityNodeInfo root : roots) {
            List<AccessibilityNodeInfo> found = new ArrayList<>();
            collect(root, found, 0, new int[]{0});
            for (AccessibilityNodeInfo node : found) {
                Rect r = new Rect();
                node.getBoundsInScreen(r);
                long area = (long) r.width() * (long) r.height();
                if (area <= 0) continue;
                if (area > bestArea || (area == bestArea && r.bottom > bestBottom)) {
                    best = node;
                    bestArea = area;
                    bestBottom = r.bottom;
                }
            }
        }
        return best;
    }

    private void collect(AccessibilityNodeInfo node, List<AccessibilityNodeInfo> out, int depth, int[] count) {
        if (node == null || depth > 60 || count[0] > 2500) return;
        count[0]++;
        try {
            if (isEditableNode(node)) out.add(node);
            int children = node.getChildCount();
            for (int i = 0; i < children; i++) {
                AccessibilityNodeInfo child = node.getChild(i);
                if (child != null) collect(child, out, depth + 1, count);
            }
        } catch (RuntimeException ignored) {
            // A node can go stale while we walk the screen.
        }
    }

    private boolean isEditableNode(AccessibilityNodeInfo node) {
        if (!node.isVisibleToUser() || !node.isEnabled()) return false;
        try {
            if (node.isEditable()) return true;
        } catch (RuntimeException ignored) {
            // Fall through to the class name check.
        }
        if (FreebuffPlan.looksEditableClass(String.valueOf(node.getClassName()))) return true;
        try {
            for (AccessibilityNodeInfo.AccessibilityAction action : node.getActionList()) {
                if (action != null && action.getId() == AccessibilityNodeInfo.ACTION_SET_TEXT) return true;
            }
        } catch (RuntimeException ignored) {
            // No action list on this node.
        }
        return false;
    }

    private void setText(AccessibilityNodeInfo field, String words) {
        Bundle args = new Bundle();
        args.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, words);
        field.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args);
    }

    private Candidate bestSendButton(String pkg, AccessibilityNodeInfo field) {
        List<AccessibilityNodeInfo> roots = rootsFor(pkg);
        List<Candidate> found = new ArrayList<>();
        Rect fieldBounds = new Rect();
        field.getBoundsInScreen(fieldBounds);
        for (AccessibilityNodeInfo root : roots) {
            collectSendCandidates(root, fieldBounds, found, 0, new int[]{0});
        }
        Candidate best = null;
        for (Candidate c : found) {
            if (best == null || c.score > best.score) best = c;
        }
        return best;
    }

    private void collectSendCandidates(AccessibilityNodeInfo node, Rect fieldBounds,
                                       List<Candidate> out, int depth, int[] count) {
        if (node == null || depth > 60 || count[0] > 2500) return;
        count[0]++;
        try {
            if (node.isVisibleToUser() && node.isEnabled()) {
                String desc = textOf(node.getContentDescription());
                String label = textOf(node.getText());
                String resId = textOf(node.getViewIdResourceName());
                int score = 0;
                if (FreebuffPlan.isSendHint(desc)) score = Math.max(score, 12);
                if (FreebuffPlan.isSendHint(resId)) score = Math.max(score, 10);
                if (label.length() <= 20 && FreebuffPlan.isSendHint(label)) score = Math.max(score, 8);
                if (score > 0) {
                    AccessibilityNodeInfo clickable = clickableSelfOrParent(node);
                    if (clickable != null) {
                        Rect b = new Rect();
                        clickable.getBoundsInScreen(b);
                        if (!b.isEmpty()) {
                            int deltaY = Math.abs((b.top + b.bottom) / 2 - (fieldBounds.top + fieldBounds.bottom) / 2);
                            boolean sameRow = deltaY <= Math.max(fieldBounds.height(), b.height()) + 8;
                            boolean rightSide = (b.left + b.right) / 2 >= (fieldBounds.left + fieldBounds.right) / 2;
                            if (sameRow) score += 4;
                            if (rightSide) score += 2;
                            out.add(new Candidate(clickable, score));
                        }
                    }
                }
            }
            int children = node.getChildCount();
            for (int i = 0; i < children; i++) {
                AccessibilityNodeInfo child = node.getChild(i);
                if (child != null) collectSendCandidates(child, fieldBounds, out, depth + 1, count);
            }
        } catch (RuntimeException ignored) {
            // A node can go stale while we walk the screen.
        }
    }

    private AccessibilityNodeInfo clickableSelfOrParent(AccessibilityNodeInfo node) {
        AccessibilityNodeInfo cur = node;
        for (int i = 0; i < 5 && cur != null; i++) {
            if (cur.isClickable()) return cur;
            cur = cur.getParent();
        }
        return null;
    }

    private AccessibilityNodeInfo nearestRightClickable(String pkg, AccessibilityNodeInfo field) {
        List<AccessibilityNodeInfo> roots = rootsFor(pkg);
        Rect fb = new Rect();
        field.getBoundsInScreen(fb);
        if (fb.isEmpty()) return null;
        AccessibilityNodeInfo best = null;
        int bestDistance = Integer.MAX_VALUE;
        int[] count = new int[]{0};
        for (AccessibilityNodeInfo root : roots) {
            best = findRightClickable(root, fb, best, bestDistance, 0, count);
            if (best != null) {
                Rect rb = new Rect();
                best.getBoundsInScreen(rb);
                int d = Math.max(0, rb.left - fb.right);
                if (d < bestDistance) bestDistance = d;
            }
        }
        if (best == null) return null;
        Rect rb = new Rect();
        best.getBoundsInScreen(rb);
        int distance = rb.left - fb.right;
        if (distance < -fb.height() / 2 || distance > 420) return null;
        return best;
    }

    private AccessibilityNodeInfo findRightClickable(AccessibilityNodeInfo node, Rect fieldBounds,
                                                     AccessibilityNodeInfo best, int bestDistance,
                                                     int depth, int[] count) {
        if (node == null || depth > 60 || count[0] > 2500) return best;
        count[0]++;
        try {
            if (node.isVisibleToUser() && node.isEnabled() && node.isClickable()) {
                Rect b = new Rect();
                node.getBoundsInScreen(b);
                int fieldCy = (fieldBounds.top + fieldBounds.bottom) / 2;
                int nodeCy = (b.top + b.bottom) / 2;
                long nodeArea = (long) b.width() * (long) b.height();
                long fieldArea = (long) fieldBounds.width() * (long) fieldBounds.height();
                boolean sameBand = Math.abs(nodeCy - fieldCy) <= Math.max(fieldBounds.height(), b.height()) / 2 + 8;
                boolean right = b.left >= fieldBounds.right - 12;
                boolean smallEnough = nodeArea > 0 && nodeArea <= Math.max(fieldArea * 2, fieldArea + 12000);
                if (sameBand && right && smallEnough) {
                    int distance = Math.max(0, b.left - fieldBounds.right);
                    if (distance < bestDistance) {
                        best = node;
                        bestDistance = distance;
                    }
                }
            }
            int children = node.getChildCount();
            for (int i = 0; i < children; i++) {
                AccessibilityNodeInfo child = node.getChild(i);
                if (child != null) {
                    best = findRightClickable(child, fieldBounds, best, bestDistance, depth + 1, count);
                    if (best != null) {
                        Rect b = new Rect();
                        best.getBoundsInScreen(b);
                        int d = Math.max(0, b.left - fieldBounds.right);
                        if (d < bestDistance) bestDistance = d;
                    }
                }
            }
        } catch (RuntimeException ignored) {
            // A node can go stale while we walk the screen.
        }
        return best;
    }

    private List<AccessibilityNodeInfo> rootsFor(String pkg) {
        List<AccessibilityNodeInfo> roots = new ArrayList<>();
        try {
            AccessibilityNodeInfo active = getRootInActiveWindow();
            if (active != null && pkg.equals(textOf(active.getPackageName()))) {
                roots.add(active);
            }
        } catch (RuntimeException ignored) {
            // Fall through to the window list.
        }
        if (!roots.isEmpty()) return roots;
        try {
            List<AccessibilityWindowInfo> windows = getWindows();
            if (windows != null) {
                for (AccessibilityWindowInfo w : windows) {
                    if (w == null || w.getType() != AccessibilityWindowInfo.TYPE_APPLICATION) continue;
                    AccessibilityNodeInfo root = w.getRoot();
                    if (root == null) continue;
                    if (pkg.equals(textOf(root.getPackageName()))) roots.add(root);
                }
            }
        } catch (RuntimeException ignored) {
            // Android did not give us the window list.
        }
        return roots;
    }

    private static boolean containsWords(String text, String words) {
        if (text == null || words == null) return false;
        String t = text.replaceAll("\\s+", " ").trim();
        String w = words.replaceAll("\\s+", " ").trim();
        if (w.isEmpty()) return false;
        return t.equals(w) || t.contains(w);
    }

    private static String textOf(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    private static String shortError(Throwable e) {
        String m = e.getMessage();
        if (m == null || m.trim().isEmpty()) return e.getClass().getSimpleName();
        return m.length() > 80 ? m.substring(0, 77) + "..." : m;
    }
}
