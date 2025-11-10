// QTouchMVC.java
package qtouch;

import javax.swing.*;

/**
 * ============================================================
 * QTouchMVC - Application Entry Point (MVC bootstrap)
 * ============================================================
 * <p>
 * Responsibilities:
 * 1) Set a system Look & Feel (best-effort).
 * 2) Show a blocking splash screen (on the main thread).
 * 3) Create Model, View, Controller.
 * 4) Defer GUI construction to the Swing EDT via invokeLater.
 * </p>
 */
public class QTouchMVC {

    /**
     * Build MVC parts and hand control to the controller.
     * <p>
     * NOTE: The {@link QTouchGUI} constructor should NOT call setVisible(true).
     * The controller's initialize() will finish wiring and show the frame.
     * </p>
     */
    public QTouchMVC() {
        // Create Model (state & logic), View (Swing UI), Controller (glue)
        QTouchModel model = new QTouchModel();
        QTouchGUI view   = new QTouchGUI(false); // ctor builds but does NOT show window
        QTouchController controller = new QTouchController(model, view);

        // Kick off initialization: wires listeners, updates UI, starts timers, shows frame
        controller.initialize();
    }

    /**
     * Program entry point.
     * <ol>
     *   <li>Apply system Look & Feel.</li>
     *   <li>Show a blocking splash image (non-EDT is fine here).</li>
     *   <li>Construct MVC on the Swing Event Dispatch Thread.</li>
     * </ol>
     */
    public static void main(String[] args) {
        // 1) Try to use the host OS look-and-feel for native appearance.
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {
            // If this fails, Swing falls back to default L&F; safe to ignore.
        }

        // 2) Show splash screen *blocking* on the main thread (not the EDT).
        //    This ensures the splash is visible before we start heavy UI work.
        new QTouchSplashScreen(3000, "images/SPLASHSCREEN.jpg").showSplashSafe();

        // 3) Build the MVC on the Swing EDT to keep UI thread-safe.
        SwingUtilities.invokeLater(QTouchMVC::new);
    }
}
