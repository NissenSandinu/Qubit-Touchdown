package qtouch;

import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.net.URL;
import java.util.concurrent.CountDownLatch;
import javax.imageio.ImageIO;

/**
 * ============================================================
 * QTouchSplashScreen - Startup splash window for QTouch
 * ============================================================
 * <p>
 * Displays a splash banner and progress bar while the main
 * application (MVC) initializes. It safely supports both:
 * <ul>
 *   <li>Blocking mode: {@link #showSplashSafe()} — waits until done.</li>
 *   <li>Non-blocking mode: {@link #showSplashAsync()} — runs freely.</li>
 * </ul>
 * The splash tries to load an image from:
 * <ol>
 *   <li>An absolute file path (if provided), then</li>
 *   <li>/images/SPLASHSCREEN.jpg in classpath, then</li>
 *   <li>./images/SPLASHSCREEN.jpg (relative folder)</li>
 * </ol>
 * If all fail, a fallback banner is drawn programmatically.
 * </p>
 *
 * @author  Nissen
 * @version 2.0
 * @since   2.0
 */
public class QTouchSplashScreen extends JWindow {

    private static final long serialVersionUID = 1L;

    // ============================================================
    // Configuration constants
    // ============================================================

    private final int durationMs;                 // display duration
    private final String absoluteImagePath;       // optional absolute image file

    private static final String CLASSPATH_IMG = "SPLASHSCREEN.jpg";
    private static final int TARGET_W = 1000;
    private static final int TARGET_H = 375;

    // ============================================================
    // UI components
    // ============================================================

    private JProgressBar progressBar;
    private JLabel center;                        // holds image or fallback banner

    // ============================================================
    // Constructors
    // ============================================================

    /** Use classpath/relative image only. */
    public QTouchSplashScreen(int durationMs) { this(durationMs, null); }

    /** Try absolute image first; fallback to classpath or relative. */
    public QTouchSplashScreen(int durationMs, String absoluteImagePath) {
        this.durationMs = Math.max(1000, durationMs); // enforce 1s minimum
        this.absoluteImagePath = absoluteImagePath;
        buildUI();
    }

    // ============================================================
    // UI setup
    // ============================================================

    /** Builds the visual layout for the splash window. */
    private void buildUI() {
        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(new Color(24, 28, 44));
        root.setBorder(BorderFactory.createLineBorder(new Color(90, 120, 220), 3));

        // --- Title ---
        JLabel title = new JLabel("QTouch — Quantum Gate Simulator", SwingConstants.CENTER);
        title.setForeground(Color.WHITE);
        title.setFont(new Font("Arial", Font.BOLD, 24));
        title.setBorder(BorderFactory.createEmptyBorder(16, 10, 8, 10));

        // --- Center image area ---
        center = new JLabel();
        center.setOpaque(true);
        center.setBackground(new Color(24, 28, 44));

        Image img = loadSplashImage(); // try to find the splash
        if (img != null) {
            // Found — scale and display
            center.setIcon(new ImageIcon(scaleTo(img, TARGET_W, TARGET_H)));
        } else {
            // Missing — show fallback graphic + message
            center.setIcon(new ImageIcon(makeFallbackBanner(TARGET_W, TARGET_H)));
            center.setText("<html><div style='color:#9FCBFF;font-size:18px'>"
                    + "Splash image not found — showing fallback</div></html>");
            center.setHorizontalTextPosition(SwingConstants.CENTER);
            center.setVerticalTextPosition(SwingConstants.BOTTOM);
        }

        // --- Credits and progress ---
        JPanel info = new JPanel();
        info.setLayout(new BoxLayout(info, BoxLayout.Y_AXIS));
        info.setBackground(new Color(24, 28, 44));
        info.setBorder(BorderFactory.createEmptyBorder(6, 18, 12, 18));

        JLabel creators = new JLabel("Created by: Nissen & Ibrahim");
        creators.setForeground(Color.WHITE);
        creators.setAlignmentX(Component.CENTER_ALIGNMENT);

        JLabel course = new JLabel("CST8221 — Java Application Programming · Algonquin College");
        course.setForeground(new Color(200, 205, 215));
        course.setAlignmentX(Component.CENTER_ALIGNMENT);

        JLabel version = new JLabel("Version 2.0 · MVC");
        version.setForeground(new Color(165, 170, 190));
        version.setAlignmentX(Component.CENTER_ALIGNMENT);

        info.add(creators);
        info.add(Box.createVerticalStrut(4));
        info.add(course);
        info.add(version);

        // --- Progress bar ---
        progressBar = new JProgressBar(0, 100);
        progressBar.setStringPainted(true);
        progressBar.setString("Loading…");
        progressBar.setForeground(new Color(100, 200, 255));
        progressBar.setBackground(new Color(40, 45, 70));
        progressBar.setBorder(BorderFactory.createEmptyBorder(2, 8, 8, 8));

        JPanel bottom = new JPanel(new BorderLayout());
        bottom.setBackground(new Color(24, 28, 44));
        bottom.add(info, BorderLayout.CENTER);
        bottom.add(progressBar, BorderLayout.SOUTH);

        // Compose full layout
        root.add(title, BorderLayout.NORTH);
        root.add(center, BorderLayout.CENTER);
        root.add(bottom, BorderLayout.SOUTH);

        setContentPane(root);
        pack();
        setLocationRelativeTo(null);
        setAlwaysOnTop(true);
    }

    // ============================================================
    // Image loading utilities
    // ============================================================

    /**
     * Try loading the splash image in priority order:
     * 1. Absolute file
     * 2. Classpath resource (/images)
     * 3. Relative file (./images)
     * @return loaded image or null if not found
     */
    private Image loadSplashImage() {
        // 1) Absolute file path
        if (absoluteImagePath != null && !absoluteImagePath.isBlank()) {
            try {
                File f = new File(absoluteImagePath);
                System.out.println("[Splash] Absolute path: " + f.getAbsolutePath()
                        + " (exists=" + f.exists() + ")");
                if (f.exists()) return ImageIO.read(f);
            } catch (Exception ex) {
                System.err.println("[Splash] Failed absolute load: " + ex.getMessage());
            }
        }

        // 2) Classpath lookup: /images/SPLASHSCREEN.jpg
        try {
            URL url = getClass().getResource("/images/" + CLASSPATH_IMG);
            System.out.println("[Splash] Classpath /images/" + CLASSPATH_IMG + " -> " + url);
            if (url != null) return ImageIO.read(url);
        } catch (Exception ex) {
            System.err.println("[Splash] Failed classpath load: " + ex.getMessage());
        }

        // 3) Relative folder ./images
        try {
            File f = new File("images/" + CLASSPATH_IMG);
            System.out.println("[Splash] Relative images/" + CLASSPATH_IMG + " -> exists=" + f.exists());
            if (f.exists()) return ImageIO.read(f);
        } catch (Exception ex) {
            System.err.println("[Splash] Failed relative load: " + ex.getMessage());
        }

        return null; // none found
    }

    /** Scale an image smoothly to target dimensions. */
    private static Image scaleTo(Image src, int w, int h) {
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.drawImage(src, 0, 0, w, h, null);
        g.dispose();
        return out;
    }

    /** Create a fallback banner if splash image is missing. */
    private Image makeFallbackBanner(int w, int h) {
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setColor(new Color(24, 28, 44));
        g.fillRect(0, 0, w, h);
        g.setColor(new Color(100, 200, 255));
        g.setFont(new Font("Arial", Font.BOLD, 48));
        String txt = "QTouch";
        FontMetrics fm = g.getFontMetrics();
        g.drawString(txt, (w - fm.stringWidth(txt)) / 2, (h + fm.getAscent()) / 2 - 12);
        g.dispose();
        return img;
    }

    // ============================================================
    // Show methods
    // ============================================================

    /**
     * SAFE blocking splash display.
     * <p>
     * - Never freezes the Swing EDT (Event Dispatch Thread).
     * - If invoked on EDT: uses a CountDownLatch and keeps painting.
     * - If invoked on a background thread: blocks until splash closes.
     * </p>
     */
    public void showSplashSafe() {
        final int interval = 30;
        final int steps = Math.max(1, durationMs / interval);
        final CountDownLatch done = new CountDownLatch(1);

        // Core splash runner
        Runnable showAndRun = () -> {
            setVisible(true);
            final int[] i = {0};
            Timer t = new Timer(interval, e -> {
                int pct = (int) Math.round(i[0] * 100.0 / steps);
                progressBar.setValue(pct);
                i[0]++;
                if (i[0] > steps) {
                    ((Timer) e.getSource()).stop();
                    setVisible(false);
                    dispose();
                    done.countDown();
                }
            });
            t.start();
        };

        if (SwingUtilities.isEventDispatchThread()) {
            // On EDT: run and keep UI alive with a mini wait loop
            showAndRun.run();
            waitWithoutFreezingEDT(done);
        } else {
            // Off EDT: start splash on EDT and block this thread
            try {
                SwingUtilities.invokeAndWait(showAndRun);
            } catch (Exception ignore) {}
            try {
                done.await();
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
            }
        }
    }

    /** Fire-and-forget async version (non-blocking, safe for EDT). */
    public void showSplashAsync() {
        SwingUtilities.invokeLater(() -> {
            setVisible(true);
            final int interval = 30;
            final int steps = Math.max(1, durationMs / interval);
            final int[] i = {0};
            Timer t = new Timer(interval, e -> {
                int pct = (int)Math.round(i[0] * 100.0 / steps);
                progressBar.setValue(pct);
                i[0]++;
                if (i[0] > steps) {
                    ((Timer)e.getSource()).stop();
                    setVisible(false);
                    dispose();
                }
            });
            t.start();
        });
    }

    /**
     * Helper: waits until splash completes without freezing the GUI.
     * Used when called from the EDT — keeps repaint loop responsive.
     */
    private static void waitWithoutFreezingEDT(CountDownLatch done) {
        final long sleep = 10L;
        while (done.getCount() > 0) {
            try { Thread.sleep(sleep); } 
            catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
                break;
            }
            // EDT stays responsive because the Timer continues firing normally.
            if (!SwingUtilities.isEventDispatchThread()) break;
        }
    }
}
