package qtouch;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.util.Locale;

/**
 * ============================================================
 * QTouchController - Controller Component (MVC)
 * ============================================================
 * <p>
 * This class acts as the bridge between the Model (QTouchModel)
 * and the View (QTouchGUI). It handles all user actions (buttons,
 * menus, timers), updates the model, and tells the view what to display.
 * </p>
 */
public class QTouchController implements ActionListener {

    /** Reference to Model (stores game data and logic) */
    private final QTouchModel model;

    /** Reference to View (manages GUI) */
    private final QTouchGUI view;

    /** Timer to handle per-second updates like countdown */
    private Timer uiTimer;

    // ------------------------------------------------------------
    // Constructor
    // ------------------------------------------------------------
    public QTouchController(QTouchModel model, QTouchGUI view) {
        this.model = model;
        this.view = view;
    }

    // ------------------------------------------------------------
    // INITIALIZATION
    // ------------------------------------------------------------
    public void initialize() {
        // Bind controller to the view and initialize GUI
        view.setController(this);
        view.initializeGUI();

        // Connect event listeners to all menus and buttons
        wireAllEventHandlers();

        // Initialize UI state and values from model
        view.updatePileDisplays();
        view.updateScores(model.getScore(1), model.getScore(2));
        view.setCurrentPlayer(model.getCurrentPlayer());

        // Disable Roll/Draw buttons until Play is pressed
        view.setActionButtonsEnabled(false);

        // Start the main UI timer (for countdowns)
        startUITimer();

        // Game starts in idle state
        model.setGameStarted(false);
        view.updateTimerDisplay(30);
        updateStatus("Ready. Click Play to start!");
    }

    // ------------------------------------------------------------
    // EVENT WIRING
    // ------------------------------------------------------------

    /** Attaches listeners to all menus and buttons */
    public void wireAllEventHandlers() {
        wireMenuBar(view.getMenuBarComponent());
        wireComponentTree(view.getContentPane());
    }

    /** Attaches this controller to all menu items */
    private void wireMenuBar(JMenuBar menuBar) {
        if (menuBar == null) return;
        for (int i = 0; i < menuBar.getMenuCount(); i++) {
            JMenu menu = menuBar.getMenu(i);
            if (menu != null) wireMenu(menu);
        }
    }

    /** Recursively attaches to submenus too */
    private void wireMenu(JMenu menu) {
        for (Component comp : menu.getMenuComponents()) {
            if (comp instanceof JMenuItem item) {
                // Remove any old listeners to avoid duplicates
                for (ActionListener l : item.getActionListeners()) item.removeActionListener(l);
                item.addActionListener(this);

                // Recurse into submenus if needed
                if (comp instanceof JMenu sub) wireMenu(sub);
            }
        }
    }

    /** Scans through all components and attaches controller to buttons */
    private void wireComponentTree(Container container) {
        for (Component comp : container.getComponents()) {
            if (comp instanceof JButton b) {
                String cmd = b.getActionCommand();
                // Only attach to relevant action commands
                if (cmd != null &&
                        (cmd.startsWith("PLAY_CARD_") ||
                         "ROLL_DICE".equals(cmd) ||
                         "DRAW_CARD".equals(cmd) ||
                         "START_GAME".equals(cmd) ||
                         QTouchModel.EVENT_NEW_GAME.equals(cmd) ||
                         "CONFIG_CARDS".equals(cmd))) {
                    for (ActionListener l : b.getActionListeners()) b.removeActionListener(l);
                    b.addActionListener(this);
                }
            } else if (comp instanceof Container child) {
                wireComponentTree(child);
            }
        }
    }

    // ------------------------------------------------------------
    // MAIN ACTION HANDLER
    // ------------------------------------------------------------
    @Override
    public void actionPerformed(ActionEvent e) {
        String cmd = e.getActionCommand();
        System.out.println("Action performed: " + cmd);

        try {
            // Handle buttons and menu actions
            if ("START_GAME".equals(cmd)) { handleStartGame(); return; }
            if (QTouchModel.EVENT_NEW_GAME.equals(cmd)) { handleNewGame(); return; }
            if ("CONFIG_CARDS".equals(cmd)) { handleCardConfig(); return; }
            if (cmd != null && cmd.startsWith("PLAY_CARD_")) { handleCardPlay(cmd); return; }

            // Common game controls
            switch (cmd) {
                case "ROLL_DICE" -> { handleRollDice(); return; }
                case "DRAW_CARD" -> { handleDrawCard(); return; }
                case "SHOW_ABOUT" -> { view.showAboutDialog(); return; }
                default -> { /* fall through to menu patterns below */ }
            }

            // Player customization menu (edit names/colors)
            if ("EDIT_PLAYER_1".equals(cmd) || "EDIT_PLAYER_2".equals(cmd)) {
                int p = "EDIT_PLAYER_1".equals(cmd) ? 1 : 2;
                QTouchGUI.PlayerSettings ps = view.promptPlayerSettings(p);
                if (ps != null) {
                    view.setPlayerNameAndColor(p, ps.name, ps.color);
                    updateStatus("Updated Player " + p + " → " + ps.name);
                }
                return;
            }

            // Language switching (rebuilds entire UI)
            if (cmd != null && cmd.startsWith("LANG_")) {
                switch (cmd) {
                    case "LANG_EN" -> view.switchLanguage(Locale.ENGLISH);
                    case "LANG_FR" -> view.switchLanguage(Locale.FRENCH);
                    case "LANG_AR" -> view.switchLanguage(new Locale("ar"));
                }
                SwingUtilities.invokeLater(this::wireAllEventHandlers);
                return;
            }

            // Look & Feel changes (Swing themes)
            if (cmd != null && cmd.startsWith("LAF_")) {
                String lafClass = cmd.substring("LAF_".length());
                view.setLookAndFeel(lafClass);
                SwingUtilities.updateComponentTreeUI(view);
                view.pack();
                SwingUtilities.invokeLater(this::wireAllEventHandlers);
                return;
            }

            // Color themes
            if (cmd != null && cmd.startsWith("THEME_")) {
                switch (cmd) {
                    case "THEME_DEFAULT" -> view.changeTheme(QTouchGUI.ColorTheme.DEFAULT);
                    case "THEME_BLUE"    -> view.changeTheme(QTouchGUI.ColorTheme.BLUE);
                    case "THEME_GREEN"   -> view.changeTheme(QTouchGUI.ColorTheme.GREEN);
                }
                SwingUtilities.invokeLater(this::wireAllEventHandlers);
                return;
            }

        } catch (Exception ex) {
            ex.printStackTrace();
            JOptionPane.showMessageDialog(view, "Unexpected error:\n" + ex.getMessage(),
                    "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    // ------------------------------------------------------------
    // TIMER MANAGEMENT
    // ------------------------------------------------------------

    /** Starts the 1-second UI timer that updates countdowns */
    private void startUITimer() {
        if (uiTimer != null) uiTimer.stop();

        uiTimer = new Timer(1000, e -> {
            int t = model.getTimeRemaining();
            // When time runs out → switch player
            if (t <= 0 && model.isGameStarted()) {
                handleTimeOut();
                return;
            }
            if (model.isTimerRunning()) {
                view.updateTimerDisplay(t);
            }
        });
        uiTimer.start();
    }

    /** Stops all timers cleanly */
    private void stopAllTimers() {
        if (uiTimer != null) uiTimer.stop();
        model.stopTimer();
    }

    // ------------------------------------------------------------
    // GAME HANDLER METHODS
    // ------------------------------------------------------------

    /** Called when Play button is pressed */
    private void handleStartGame() {
        if (!model.isGameStarted()) {
            model.setGameStarted(true);
            view.setCurrentPlayer(model.getCurrentPlayer());
            model.startTimer();
            view.updateTimerDisplay(30);

            // Enable buttons after Play is clicked
            view.setActionButtonsEnabled(true);

            updateStatus("Game started! Player " + model.getCurrentPlayer() + "'s turn - 30 seconds remaining!");
            view.refreshCardPanels(model.getNumCards());
        } else {
            updateStatus("Game already started.");
        }
    }

    /** Resets everything for a new game */
    private void handleNewGame() {
        stopAllTimers();
        model.resetGame();
        view.updateScores(model.getScore(1), model.getScore(2));
        view.refreshCardPanels(model.getNumCards());
        view.setCurrentPlayer(model.getCurrentPlayer());
        view.updatePileDisplays();
        view.updateBoardImage();
        view.updateTimerDisplay(30);
        model.setGameStarted(false);

        // Disable Roll/Draw buttons again
        view.setActionButtonsEnabled(false);

        updateStatus("New game! Click Play to begin.");
    }

    /** Opens dialog for configuring number of cards per player */
    private void handleCardConfig() {
        int newCount = view.showCardConfigDialog();
        if (newCount > 0) {
            try {
                model.setNumCards(newCount);

                stopAllTimers();
                view.refreshCardPanels(newCount);
                view.updatePileDisplays();
                view.updateScores(model.getScore(1), model.getScore(2));
                view.setCurrentPlayer(model.getCurrentPlayer());
                view.updateBoardImage();
                view.updateTimerDisplay(30);

                model.setGameStarted(false);
                view.setActionButtonsEnabled(false);

                updateStatus("Cards per player set to " + newCount + ". Click Play to begin.");
            } catch (QTouchException ex) {
                JOptionPane.showMessageDialog(view, ex.getMessage(), "Invalid Configuration", JOptionPane.ERROR_MESSAGE);
            }
        } else {
            updateStatus("Card configuration cancelled.");
        }
    }

    /** Called automatically when timer hits 0 */
    private void handleTimeOut() {
        model.stopTimer();
        int prevPlayer = model.getCurrentPlayer();
        updateStatus("Time's up! Player " + prevPlayer + " lost their turn.");

        // Move to next player
        model.nextTurn();
        int newPlayer = model.getCurrentPlayer();
        view.setCurrentPlayer(newPlayer);

        // Reset timer for next player
        view.updateTimerDisplay(30);
        view.refreshCardPanels(model.getNumCards());

        model.startTimer();
        updateStatus("Player " + newPlayer + "'s turn - 30 seconds remaining!");
    }

    /** Called when a player plays a card */
    private void handleCardPlay(String actionCommand) {
        String[] parts = actionCommand.split("_");
        if (parts.length < 4) return;

        String cardType = parts[2];
        int player = Integer.parseInt(parts[3]);
        int currentPlayer = model.getCurrentPlayer();

        // Validate current player's turn
        if (player != currentPlayer) {
            updateStatus("Player " + player + ", wait your turn! Current player: " + currentPlayer);
            return;
        }
        // Must press Play first
        if (!model.isGameStarted()) {
            updateStatus("Press Play to start the game first.");
            return;
        }

        // Attempt to play the card
        if (model.playCard(cardType)) {
            int p1 = model.getScore(1);
            int p2 = model.getScore(2);

            updateStatus("Player " + player + " played " + cardType + " gate!");
            view.updateScores(p1, p2);
            view.updatePileDisplays();
            view.updateBoardImage();

            model.stopTimer();

            // If all cards are used, end game
            if (model.allHandsEmpty()) {
                stopAllTimers();
                handleGameEnd();
                return;
            }

            // Switch turns
            model.nextTurn();
            int newPlayer = model.getCurrentPlayer();
            view.setCurrentPlayer(newPlayer);

            model.startTimer();
            view.updateTimerDisplay(30);
            view.refreshCardPanels(model.getNumCards());

            updateStatus((p1 == p2 ? "Tied " + p1 + "-" + p2 + ". " :
                    (p1 > p2 ? "P1 leads " + p1 + "-" + p2 + ". " :
                            "P2 leads " + p2 + "-" + p1 + ". ")) +
                    "Player " + newPlayer + "'s turn - 30 seconds remaining!");
        } else {
            updateStatus("Cannot play " + cardType + " card!");
        }
    }

    /** Handles the Roll Dice button */
    private void handleRollDice() {
        if (!model.isGameStarted()) {
            updateStatus("Press Play to start the game first.");
            return;
        }

        model.stopTimer();

        // Generate random roll between 1–6
        int roll = (int) (Math.random() * 6) + 1;
        model.setLastDiceRoll(roll);
        view.setDiceRoll(roll);

        updateStatus("Player " + model.getCurrentPlayer() + " rolled: " + roll);

        // Switch to next player
        model.nextTurn();
        int newPlayer = model.getCurrentPlayer();
        view.setCurrentPlayer(newPlayer);

        // Restart timer
        model.startTimer();
        view.updateTimerDisplay(30);
        view.refreshCardPanels(model.getNumCards());

        updateStatus("Player " + newPlayer + "'s turn - 30 seconds remaining!");
    }

    /** Handles Draw Card button */
    private void handleDrawCard() {
        if (!model.isGameStarted()) {
            updateStatus("Press Play to start the game first.");
            return;
        }

        int currentPlayer = model.getCurrentPlayer();

        if (model.getDrawPileSize() > 0) {
            // Draw top card from deck
            String drawn = model.getDrawPile().get(0);
            model.getDrawPile().remove(0);
            model.getPlayerHand(currentPlayer).add(drawn);

            updateStatus("Player " + currentPlayer + " drew a card!");

            model.stopTimer();

            // Switch to next player
            model.nextTurn();
            int newPlayer = model.getCurrentPlayer();
            view.setCurrentPlayer(newPlayer);

            model.startTimer();
            view.updateTimerDisplay(30);
            view.refreshCardPanels(model.getNumCards());

            updateStatus("Player " + newPlayer + "'s turn - 30 seconds remaining!");
            view.updatePileDisplays();
        } else {
            updateStatus("Draw pile is empty.");
        }
    }

    /** Displays game-over message and disables buttons */
    private void handleGameEnd() {
        int score1 = model.getScore(1);
        int score2 = model.getScore(2);

        view.updateScores(score1, score2);

        String winnerMessage;
        if (score1 > score2) {
            winnerMessage = "Player 1 wins! " + score1 + " - " + score2;
        } else if (score2 > score1) {
            winnerMessage = "Player 2 wins! " + score2 + " - " + score1;
        } else {
            winnerMessage = "It's a tie! " + score1 + " - " + score2;
        }

        updateStatus("Game Over! " + winnerMessage);

        // Disable roll/draw buttons again
        view.setActionButtonsEnabled(false);

        // Show popup with final scores
        JOptionPane.showMessageDialog(view,
                "GAME OVER!\n\n" +
                        "Final Scores:\n" +
                        "Player 1: " + score1 + " points\n" +
                        "Player 2: " + score2 + " points\n\n" +
                        winnerMessage,
                "Game Over",
                JOptionPane.INFORMATION_MESSAGE);
    }

    // ------------------------------------------------------------
    // UTILITY
    // ------------------------------------------------------------
    /** Updates status label and prints to console */
    private void updateStatus(String message) {
        if (view != null) view.updateStatus(message);
        System.out.println("Status: " + message);
    }

    /** Returns model reference */
    public QTouchModel getModel() { return model; }
}
