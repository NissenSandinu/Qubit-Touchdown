package qtouch;

import java.util.*;
import java.util.Timer;
import java.util.TimerTask;

/**
 * ============================================================
 * QTouchModel - Core Data/Logic Model for QTouch (MVC: Model)
 * ============================================================
 * <p>
 * Holds all game state and pure logic:
 * - Players, hands, scores, draw/discard piles
 * - Circuit grid and gate placement
 * - Turn management and dice roll storage
 * - Timer countdown (per-turn), without UI concerns
 *
 * The Controller (QTouchController) drives state transitions and
 * observes timeout by reading {@link #getTimeRemaining()} and
 * {@link #isTimerRunning()}.
 * </p>
 */
public class QTouchModel {

    // ============================================================
    // Constants (cards/gates, board size, limits, events)
    // ============================================================

    // Gate codes used in circuit and cards
    public static final String GATE_HADAMARD = "H";
    public static final String GATE_PAULI_X  = "X";
    public static final String GATE_PAULI_Y  = "Y";
    public static final String GATE_PAULI_Z  = "Z";
    public static final String GATE_S        = "S";
    public static final String GATE_T        = "T";
    public static final String GATE_M        = "M";
    public static final String GATE_I        = "I";
    public static final String GATE_R        = "R";
    
    
    public static final String GATE_CNOT     = "CNOT";
    public static final String GATE_EMPTY    = "EMPTY";

    // Board (circuit) dimensions
    public static final int NUM_QUBITS        = 4;
    public static final int NUM_POSITIONS     = 6;

    // Hand sizing rules (min/max + default) — validated in setNumCards()
    public static final int MIN_NUM_CARDS     = 4;
    public static final int MAX_NUM_CARDS     = 6;
    public static final int DEFAULT_NUM_CARDS = MIN_NUM_CARDS;

    // Total draw pile size (pre-shuffled from allowed card types)
    public static final int DRAW_PILE_SIZE    = 44;

    // Event command strings (used by controller/menus)
    public static final String EVENT_NEW_GAME       = "NEW_GAME";
    public static final String EVENT_RESET          = "RESET";
    public static final String EVENT_MODE_SWITCH    = "MODE_SWITCH";
    public static final String EVENT_PLACE_GATE     = "PLACE_GATE";
    public static final String EVENT_RUN_SIMULATION = "RUN_SIMULATION";

    // Model-wide modes and high-level state
    public enum Mode { DESIGN, PLAY }
    public enum GameState { READY, PLAYING, PAUSED, FINISHED }

    // ============================================================
    // Core state
    // ============================================================

    private Mode currentMode;                 // UI mode (design vs play) — informational
    private GameState gameState;              // High-level lifecycle state
    private String[][] circuit;              // Circuit grid [qubit][position]
    private int[] measurementResults;        // Placeholder for future simulation
    private int score;                        // Optional aggregate score (unused in 2-player tallies)
    private int numCards;                     // Hand size per player (validated range)
    private Locale currentLocale;             // i18n locale
    private ResourceBundle messages;          // i18n bundle
    private int lastDiceRoll;                 // Last roll value (1..6)

    // ============================================================
    // Timer state (per-turn countdown)
    // ============================================================

    private Timer playerTimer;                // Java util Timer for countdown
    private int timeRemaining;                // Seconds remaining in current turn
    private boolean timerRunning;             // True while countdown is active

    // ============================================================
    // Gameplay state
    // ============================================================

    private boolean gameStarted = false;      // Guard for actions before "Play"
    public boolean isGameStarted() { return gameStarted; }
    public void setGameStarted(boolean started) { this.gameStarted = started; }

    private int currentPlayer;                // 1 or 2
    private final Map<Integer, List<String>> playerCards = new HashMap<>(); // hands
    private final Map<Integer, Integer> playerScores = new HashMap<>();     // per-player scores
    private final String[] cardTypes = {"H", "X", "Y", "S", "Z"};           // deck composition

    private int currentPosition = 0;          // next column index to try placing a gate
    private final Map<String, Integer> gatePositions = new HashMap<>();     // debug/trace positions

    private final List<String> drawPile = new ArrayList<>();                // top = index 0
    private final List<String> discardPile = new ArrayList<>();             // top = last element
    private int currentBoardImage = 0;        // index used by the view to pick board image

    // ============================================================
    // Constructor
    // ============================================================

    /**
     * Initialize model with defaults and deal a fresh game.
     */
    public QTouchModel() {
        this.currentMode = Mode.DESIGN;
        this.gameState = GameState.READY;
        this.numCards = DEFAULT_NUM_CARDS;
        this.currentLocale = Locale.ENGLISH;

        this.circuit = new String[NUM_QUBITS][NUM_POSITIONS];
        this.measurementResults = new int[NUM_QUBITS];

        initializeCircuit();
        loadResourceBundle();
        resetGame();
    }

    // ============================================================
    // Initialization helpers
    // ============================================================

    /** Fill circuit with EMPTY and reset measurement placeholders. */
    private void initializeCircuit() {
        for (int q = 0; q < NUM_QUBITS; q++) {
            Arrays.fill(circuit[q], GATE_EMPTY);
            measurementResults[q] = -1;
        }
    }

    /** Load i18n bundle for currentLocale if present (optional). */
    private void loadResourceBundle() {
        try {
            messages = ResourceBundle.getBundle("QTouchMessages", currentLocale);
        } catch (Exception e) {
            messages = null; // fallback to literals
        }
    }

    // ============================================================
    // New game / Reset
    // ============================================================

    /**
     * Fully reset all game state:
     * - Scores, hands, piles, board image, timer, circuit
     * - Current player -> 1
     * - Redeal with current {@link #numCards}
     */
    public void resetGame() {
        gameState = GameState.READY;
        score = 0;
        currentPlayer = 1;
        currentPosition = 0;
        currentBoardImage = 0;
        gatePositions.clear();

        // Reset timer state
        stopTimer();
        timeRemaining = 30;
        timerRunning = false;

        // Clear board + players
        initializeCircuit();
        playerCards.clear();
        playerScores.clear();

        // Build piles and deal
        initializeDecks();
        dealInitialHands();

        // Start both scores at zero
        playerScores.put(1, 0);
        playerScores.put(2, 0);
    }

    /** Create and shuffle a new draw pile, clear discard. */
    private void initializeDecks() {
        drawPile.clear();
        discardPile.clear();

        // Simple repeated pattern of allowed card types
        for (int i = 0; i < DRAW_PILE_SIZE; i++) {
            String cardType = cardTypes[i % cardTypes.length];
            drawPile.add(cardType);
        }
        Collections.shuffle(drawPile);
    }

    /** Deal {@link #numCards} to each player from the draw pile. */
    private void dealInitialHands() {
        playerCards.put(1, new ArrayList<>());
        playerCards.put(2, new ArrayList<>());

        for (int i = 0; i < numCards; i++) {
            if (!drawPile.isEmpty()) playerCards.get(1).add(drawPile.remove(0));
            if (!drawPile.isEmpty()) playerCards.get(2).add(drawPile.remove(0));
        }

        // Debug visibility for console
        System.out.println("Player 1 hand: " + playerCards.get(1));
        System.out.println("Player 2 hand: " + playerCards.get(2));
        System.out.println("Draw pile size: " + drawPile.size());
    }

    // ============================================================
    // Accessors / Mutators
    // ============================================================

    public Mode getCurrentMode() { return currentMode; }
    public GameState getGameState() { return gameState; }
    public int getScore() { return score; }
    public int getScore(int player) { return playerScores.getOrDefault(player, 0); }
    public int getNumCards() { return numCards; }

    /**
     * Update the number of cards per hand (validated) and rebuild game state.
     * @throws QTouchException if outside [MIN_NUM_CARDS..MAX_NUM_CARDS]
     */
    public void setNumCards(int numCards) throws QTouchException {
        if (numCards < MIN_NUM_CARDS || numCards > MAX_NUM_CARDS) {
            throw new QTouchException(
                "Cards per player must be between " + MIN_NUM_CARDS + " and " + MAX_NUM_CARDS + "."
            );
        }
        this.numCards = numCards;
        resetGame(); // redeal & rebuild with new hand size
    }

    public int getCurrentPlayer() { return currentPlayer; }

    /** Toggle between player 1 and 2. */
    public void nextTurn() { currentPlayer = (currentPlayer == 1) ? 2 : 1; }

    /** Add to a player's score (can be negative for penalties if needed). */
    public void addScore(int player, int delta) {
        playerScores.put(player, getScore(player) + delta);
    }

    public List<String> getPlayerHand(int player) { return playerCards.get(player); }
    public List<String> getDrawPile() { return drawPile; }
    public int getDrawPileSize() { return drawPile.size(); }
    public int getDiscardPileSize() { return discardPile.size(); }
    public String getTopDiscardCard() { return discardPile.isEmpty() ? null : discardPile.get(discardPile.size() - 1); }

    public void setLastDiceRoll(int roll) { this.lastDiceRoll = roll; }
    public int getLastDiceRoll() { return lastDiceRoll; }

    public int getCurrentBoardImage() { return currentBoardImage; }

    public String[][] getCircuitState() { return circuit; }

    // ============================================================
    // Card / Board logic
    // ============================================================

    /**
     * Attempt to play a card from the current player's hand:
     * - Remove from hand, push to discard
     * - +1 score for the acting player
     * - Place a gate into the circuit (simple left-to-right fill)
     * - Draw a replacement from the draw pile if available
     * - Advance board image index for the View
     * @param card the card code ("H","X","Y","S","Z")
     * @return true if the card existed and was played, otherwise false
     */
    public boolean playCard(String card) {
        List<String> hand = playerCards.get(currentPlayer);
        if (hand != null && hand.contains(card)) {
            // Move card from hand to discard
            hand.remove(card);
            discardPile.add(card);

            // Reward point
            addScore(currentPlayer, 1);

            // Place corresponding gate on circuit
            placeGateFromCard(card, currentPlayer);

            // Draw replacement if available
            if (!drawPile.isEmpty()) {
                hand.add(drawPile.remove(0));
            }

            // Step board image to show progress (view handles wrap)
            currentBoardImage = (currentBoardImage + 1) % 8;
            return true;
        }
        return false;
    }

    /**
     * Naive placement: for the current column (currentPosition),
     * place the first empty qubit cell with the given gate type,
     * then advance currentPosition to the next column.
     * @return true if placed, false if column was full
     */
    public boolean placeGateFromCard(String gateType, int player) {
        if (currentPosition >= NUM_POSITIONS) currentPosition = 0;

        for (int qubit = 0; qubit < NUM_QUBITS; qubit++) {
            if (GATE_EMPTY.equals(circuit[qubit][currentPosition])) {
                circuit[qubit][currentPosition] = gateType;
                // Keep a trace key (useful in debug)
                gatePositions.put(gateType + "_" + player + "_" + System.currentTimeMillis(), currentPosition);
                currentPosition++;
                return true;
            }
        }
        // Column full — could signal invalid move in a richer rule set
        return false;
    }

    /** @return true only if both players' hands are empty. */
    public boolean allHandsEmpty() {
        List<String> h1 = playerCards.get(1);
        List<String> h2 = playerCards.get(2);
        return (h1 == null || h1.isEmpty()) && (h2 == null || h2.isEmpty());
    }

    // ============================================================
    // Timer API (model handles countdown only; controller reacts to 0)
    // ============================================================

    /**
     * Start (or restart) the per-turn countdown at 30 seconds.
     * Controller should poll {@link #getTimeRemaining()} via its own Swing Timer.
     */
    public void startTimer() {
        if (playerTimer != null) {
            playerTimer.cancel();
        }
        timeRemaining = 30;
        timerRunning = true;

        playerTimer = new Timer();
        playerTimer.scheduleAtFixedRate(new TimerTask() {
            @Override
            public void run() {
                timeRemaining--;
                if (timeRemaining <= 0) {
                    // Stop ONLY the model timer; controller will detect and switch turns.
                    timerRunning = false;
                    playerTimer.cancel();
                }
            }
        }, 1000, 1000);
    }

    /**
     * Stop the countdown immediately and clear the timer.
     * (Does not change current player.)
     */
    public void stopTimer() {
        if (playerTimer != null) {
            playerTimer.cancel();
            playerTimer = null;
        }
        timerRunning = false;
    }

    /** @return seconds left in current turn (monotonically decreasing). */
    public int getTimeRemaining() { return timeRemaining; }

    /** @return true while the model's internal timer is ticking. */
    public boolean isTimerRunning() { return timerRunning; }

    // ============================================================
    // i18n helpers
    // ============================================================

    public Locale getCurrentLocale() { return currentLocale; }
    public ResourceBundle getMessages() { return messages; }

    /** Safe fetch from bundle with default fallback. */
    public String getMessage(String key, String defaultValue) {
        return (messages != null && messages.containsKey(key)) ? messages.getString(key) : defaultValue;
    }
}
