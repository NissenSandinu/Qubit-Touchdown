package qtouch;

import javax.swing.*;
import javax.swing.border.*;
import java.awt.*;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.image.BufferedImage;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.List;

/**
 * ============================================================
 * QTouchGUI - Main Swing User Interface for QTouch (MVC: View)
 * ============================================================
 * <p>
 * Builds all Swing UI: menus, player panels, board, controls,
 * piles, status bar, theming & localization hooks.
 * <br>
 * Controller wires events; Model holds game state.
 * </p>
 *
 * NOTE: Roll Dice / Draw Card are intentionally disabled until
 *       the user clicks Play. Use setActionButtonsEnabled().
 *
 * @author  Nissen
 * @version 2.0
 * @since   2.0
 */
public class QTouchGUI extends JFrame {

    private static final long serialVersionUID = 1L;

    // ============================================================
    // GUI COMPONENT REFS (labels, panels, buttons kept as fields so
    // controller & helpers can update them later)
    // ============================================================

    /** Bottom status message line */
    private JLabel statusBar;

    /** Player side-panel wrappers (so we can swap/rebuild content) */
    private JPanel leftPlayerPanelWrapper;
    private JPanel rightPlayerPanelWrapper;

    /** “Current Player: X” label in controls */
    private JLabel currentPlayerLabel;

    /** Center board container and the image displayed on it */
    private JPanel boardPanel;
    private JLabel boardImageLabel;

    /** Menu bar (Game / Settings / Help) */
    private JMenuBar menuBar;

    /** Draw/Discard pile text labels and the discard image */
    private JLabel drawPileLabel;
    private JLabel discardPileLabel;
    private JLabel discardPileImage;

    /** Action buttons (Play, Roll, Draw) — kept so controller can enable/disable */
    private JButton playButton;
    private JButton rollButton;
    private JButton drawButton;

    /** Score values and timer label */
    private JLabel leftScoreLabel;
    private JLabel rightScoreLabel;
    private JLabel timerLabel;

    // ============================================================
    // STATE / CONFIG
    // ============================================================

    /** Current color theme */
    private ColorTheme currentTheme;

    /** Locale + resource bundle for i18n */
    private Locale currentLocale;
    private ResourceBundle messages;

    /** Player turn displayed and the card grid size driver */
    private int currentPlayerTurn;
    private int numCards;

    /** Controller reference (wired after View construction) */
    private QTouchController controller;

    // --- Player name & color customization (persisted through rebuilds) ---
    private JLabel leftNameLabel;
    private JLabel rightNameLabel;
    private String player1Name = "Player 1";
    private String player2Name = "Player 2";
    private Color player1NameColor = Color.BLACK;
    private Color player2NameColor = Color.BLACK;

    // ============================================================
    // THEME SUPPORT
    // ============================================================

    /** Small theme palette */
    public enum ColorTheme {
        DEFAULT(new Color(245, 246, 250), Color.DARK_GRAY, Color.WHITE),
        BLUE   (new Color(225, 239, 252), Color.DARK_GRAY, Color.WHITE),
        GREEN  (new Color(233, 245, 233), new Color(30, 30, 30), Color.WHITE);

        final Color background;
        final Color foreground;
        final Color componentBackground;

        ColorTheme(Color bg, Color fg, Color compBg) {
            this.background = bg;
            this.foreground = fg;
            this.componentBackground = compBg;
        }
    }

    // ============================================================
    // CONSTRUCTOR
    // ============================================================

    /**
     * Creates the GUI with sane defaults; the Controller will call initializeGUI().
     */
    public QTouchGUI(boolean debugMode) {
        this.currentTheme = ColorTheme.DEFAULT;
        this.currentLocale = Locale.ENGLISH;
        this.currentPlayerTurn = 1;
        this.numCards = QTouchModel.DEFAULT_NUM_CARDS;
        loadBundle();
    }

    // ============================================================
    // INITIALIZATION LIFECYCLE
    // ============================================================

    /** Build menus/panels, attach basic window listeners, theme & show frame. */
    public void initializeGUI() {
        menuBar = buildMenuBar();
        setJMenuBar(menuBar);
        buildLayout();
        wireEvents();
        applyTheme();
        setupFrame();

        // IMPORTANT: these remain disabled until controller handles START_GAME.
        setActionButtonsEnabled(false);
    }

    /** Try to load localized messages for currentLocale (optional). */
    private void loadBundle() {
        try {
            messages = ResourceBundle.getBundle("QTouchMessages", currentLocale);
        } catch (Exception e) {
            messages = null; // fall back to English literals
        }
    }

    /** Helper to fetch i18n text with fallback. */
    private String msg(String key, String def) {
        return (messages != null && messages.containsKey(key)) ? messages.getString(key) : def;
    }

    // ============================================================
    // MENU BAR
    // ============================================================

    /** Build Game / Settings / Help menus with action commands. */
    private JMenuBar buildMenuBar() {
        JMenuBar bar = new JMenuBar();

        // --- Game ---
        JMenu mGame = new JMenu(msg("menu.game", "Game"));
        JMenuItem mNew = new JMenuItem(msg("menu.newgame", "New Game"));
        mNew.setActionCommand(QTouchModel.EVENT_NEW_GAME); // handled by controller

        JMenuItem mExit = new JMenuItem(msg("menu.exit", "Exit"));
        mExit.addActionListener(e -> System.exit(0));

        mGame.add(mNew);
        mGame.addSeparator();
        mGame.add(mExit);

        // --- Settings ---
        JMenu mSettings = new JMenu(msg("menu.settings", "Settings"));

        // Language submenu
        JMenu mLang = new JMenu(msg("menu.language", "Language"));
        ButtonGroup langGroup = new ButtonGroup();
        JRadioButtonMenuItem en = new JRadioButtonMenuItem("English", currentLocale.equals(Locale.ENGLISH));
        JRadioButtonMenuItem fr = new JRadioButtonMenuItem("Français", currentLocale.equals(Locale.FRENCH));
        JRadioButtonMenuItem ar = new JRadioButtonMenuItem("العربية", currentLocale.getLanguage().equals("ar"));
        en.setActionCommand("LANG_EN");
        fr.setActionCommand("LANG_FR");
        ar.setActionCommand("LANG_AR");
        langGroup.add(en); langGroup.add(fr); langGroup.add(ar);
        mLang.add(en); mLang.add(fr); mLang.add(ar);

        // Look & Feel submenu
        JMenu mLaf = new JMenu(msg("menu.lookandfeel", "Look & Feel"));
        ButtonGroup lafGroup = new ButtonGroup();
        String currentLaf = UIManager.getLookAndFeel().getClass().getName();
        for (UIManager.LookAndFeelInfo info : UIManager.getInstalledLookAndFeels()) {
            String name = info.getName();
            String className = info.getClassName();
            boolean selected = className.equals(currentLaf);
            JRadioButtonMenuItem item = new JRadioButtonMenuItem(name, selected);
            item.setActionCommand("LAF_" + className);
            lafGroup.add(item);
            mLaf.add(item);
        }

        // Theme colors
        JMenu mColors = new JMenu(msg("menu.colors", "Colors"));
        ButtonGroup colorGroup = new ButtonGroup();
        JRadioButtonMenuItem def = new JRadioButtonMenuItem(msg("theme.default", "Default"),
                currentTheme == ColorTheme.DEFAULT);
        JRadioButtonMenuItem blue = new JRadioButtonMenuItem(msg("theme.blue", "Blue"),
                currentTheme == ColorTheme.BLUE);
        JRadioButtonMenuItem green = new JRadioButtonMenuItem(msg("theme.green", "Green"),
                currentTheme == ColorTheme.GREEN);
        def.setActionCommand("THEME_DEFAULT");
        blue.setActionCommand("THEME_BLUE");
        green.setActionCommand("THEME_GREEN");
        colorGroup.add(def); colorGroup.add(blue); colorGroup.add(green);
        mColors.add(def); mColors.add(blue); mColors.add(green);

        // Player customization
        JMenu mPlayers = new JMenu("Players");
        JMenuItem editP1 = new JMenuItem("Edit Player 1…");
        editP1.setActionCommand("EDIT_PLAYER_1");
        JMenuItem editP2 = new JMenuItem("Edit Player 2…");
        editP2.setActionCommand("EDIT_PLAYER_2");
        mPlayers.add(editP1);
        mPlayers.add(editP2);

        mSettings.add(mLang);
        mSettings.add(mLaf);
        mSettings.add(mColors);
        mSettings.add(mPlayers);

        // --- Help ---
        JMenu mHelp = new JMenu(msg("menu.help", "Help"));
        JMenuItem mHowToPlay = new JMenuItem(msg("help.howtoplay", "How to Play"));
        JMenuItem mAbout = new JMenuItem(msg("help.about", "About"));
        mAbout.setActionCommand("SHOW_ABOUT");
        mHelp.add(mHowToPlay);
        mHelp.addSeparator();
        mHelp.add(mAbout);

        // Add all
        bar.add(mGame);
        bar.add(mSettings);
        bar.add(mHelp);

        return bar;
    }

    // ============================================================
    // MAIN LAYOUT (NORTH/CENTER/SOUTH)
    // ============================================================

    /** Build the top title, center tri-panel, and bottom controls/status. */
    private void buildLayout() {
        setLayout(new BorderLayout());

        // --- Title (North) ---
        JPanel titlePanel = new JPanel(new FlowLayout(FlowLayout.LEADING, 10, 8));
        JLabel title = new JLabel(msg("app.title", "QTouch - Quantum Gate Simulator"));
        title.setFont(title.getFont().deriveFont(Font.BOLD, 16f));
        titlePanel.add(title);
        add(titlePanel, BorderLayout.NORTH);

        // --- Center: Left Player | Board | Right Player ---
        JPanel centerArea = new JPanel(new BorderLayout());

        leftPlayerPanelWrapper = new JPanel(new BorderLayout());
        leftPlayerPanelWrapper.add(buildPlayerPanel("Player 1", "TAYLOR.jpg", true), BorderLayout.CENTER);
        centerArea.add(leftPlayerPanelWrapper, BorderLayout.WEST);

        boardPanel = buildBoardPanel();
        centerArea.add(boardPanel, BorderLayout.CENTER);

        rightPlayerPanelWrapper = new JPanel(new BorderLayout());
        rightPlayerPanelWrapper.add(buildPlayerPanel("Player 2", "RYAN.jpg", false), BorderLayout.CENTER);
        centerArea.add(rightPlayerPanelWrapper, BorderLayout.EAST);

        add(centerArea, BorderLayout.CENTER);

        // --- Footer (South): Controls + Status Bar ---
        JPanel footer = new JPanel(new BorderLayout());
        footer.add(buildControls(), BorderLayout.CENTER);
        add(footer, BorderLayout.SOUTH);

        // Highlight active player border
        updatePlayerHighlight();
    }

    // ============================================================
    // PLAYER PANEL BUILDERS
    // ============================================================

    /** One player panel: name/photo (top), cards (center), score (bottom). */
    private JPanel buildPlayerPanel(String borderTitle, String imageFile, boolean isLeft) {
        JPanel panel = new JPanel(new BorderLayout(5, 5));
        panel.setPreferredSize(new Dimension(200, 0));
        panel.setBorder(BorderFactory.createTitledBorder(borderTitle));

        // --- Name + Photo ---
        JPanel top = new JPanel(new BorderLayout());
        JLabel nameLabel = new JLabel(isLeft ? player1Name : player2Name, SwingConstants.CENTER);
        nameLabel.setFont(nameLabel.getFont().deriveFont(Font.BOLD, 14f));
        nameLabel.setForeground(isLeft ? player1NameColor : player2NameColor);
        if (isLeft) leftNameLabel = nameLabel; else rightNameLabel = nameLabel;

        JLabel photo = new JLabel(loadIcon(imageFile, 120, 160));
        photo.setHorizontalAlignment(SwingConstants.CENTER);
        top.add(nameLabel, BorderLayout.NORTH);
        top.add(photo, BorderLayout.CENTER);

        // --- Cards grid ---
        JPanel cardsPanel = createDynamicCardPanel(isLeft);

        // --- Score ---
        JPanel scorePanel = new JPanel(new BorderLayout());
        scorePanel.setBorder(BorderFactory.createEmptyBorder(5, 5, 5, 5));
        JLabel scoreLabel = new JLabel("SCORE", SwingConstants.CENTER);
        scoreLabel.setFont(scoreLabel.getFont().deriveFont(Font.BOLD, 12f));
        scoreLabel.setForeground(Color.DARK_GRAY);
        JLabel scoreValue = new JLabel("0", SwingConstants.CENTER);
        scoreValue.setFont(new Font("Arial", Font.BOLD, 24));
        scoreValue.setForeground(Color.BLUE);
        if (isLeft) leftScoreLabel = scoreValue; else rightScoreLabel = scoreValue;
        scorePanel.add(scoreLabel, BorderLayout.NORTH);
        scorePanel.add(scoreValue, BorderLayout.CENTER);

        // Compose
        panel.add(top, BorderLayout.NORTH);
        panel.add(new JScrollPane(cardsPanel), BorderLayout.CENTER);
        panel.add(scorePanel, BorderLayout.SOUTH);

        return panel;
    }

    /** Build grid of card buttons from the model’s current hand for a player. */
    private JPanel createDynamicCardPanel(boolean isLeftPlayer) {
        int dimension = (int) Math.ceil(Math.sqrt(numCards));
        JPanel cardsPanel = new JPanel(new GridLayout(dimension, dimension, 6, 6));
        cardsPanel.setBorder(new EmptyBorder(6, 6, 6, 6));

        // Controller not yet injected? return empty grid.
        if (controller == null) return cardsPanel;

        int player = isLeftPlayer ? 1 : 2;
        List<String> playerHand = controller.getModel().getPlayerHand(player);
        boolean isCurrentPlayer = (player == controller.getModel().getCurrentPlayer());

        if (playerHand == null) playerHand = new java.util.ArrayList<>();

        for (String cardType : playerHand) {
            String imageName = getImageNameFromCardType(cardType);
            JButton cardButton = new JButton(loadIcon(imageName, 80, 110));
            cardButton.setPreferredSize(new Dimension(90, 120));
            cardButton.setBorder(BorderFactory.createEmptyBorder());
            cardButton.setContentAreaFilled(false);
            cardButton.setActionCommand("PLAY_CARD_" + cardType + "_" + player);

            // Only current player's cards are clickable
            cardButton.setEnabled(isCurrentPlayer);
            cardButton.setToolTipText(isCurrentPlayer ? "Play " + cardType + " Gate Card" : "Not your turn");

            // Simple hover outline
            cardButton.addMouseListener(new java.awt.event.MouseAdapter() {
                public void mouseEntered(java.awt.event.MouseEvent evt) {
                    if (cardButton.isEnabled()) {
                        cardButton.setBorder(BorderFactory.createLineBorder(Color.YELLOW, 2));
                    }
                }
                public void mouseExited(java.awt.event.MouseEvent evt) {
                    cardButton.setBorder(BorderFactory.createEmptyBorder());
                }
            });

            cardsPanel.add(cardButton);
        }

        // Pad the grid so it stays square
        int totalSpaces = dimension * dimension;
        for (int i = playerHand.size(); i < totalSpaces; i++) {
            cardsPanel.add(new JLabel());
        }

        return cardsPanel;
    }

    /** Map a logical card code to its image filename (fallback to Z). */
    private String getImageNameFromCardType(String cardType) {
        if (cardType == null) {
            System.out.println("Warning: getImageNameFromCardType called with null cardType");
            return "qtcardZ.jpg";
        }
        switch (cardType) {
            case "H": return "qtcardH.jpg";
            case "X": return "qtcardX.jpg";
            case "Y": return "qtcardY.jpg";
            case "S": return "qtcardS.jpg";
            case "Z": return "qtcardZ.jpg";
            case "R": return "qtcardR.jpg";
            case "M": return "qtcardM.jpg";
            case "J": return "qtcardJ.jpg";
            case "I": return "qtcardI.jpg";
            case "0": return "qtcard0.jpg";
            
            default:
                System.out.println("Warning: Unknown card type: " + cardType + ", using default");
                return "qtcardZ.jpg";
        }
    }

    // ============================================================
    // BOARD PANEL (CENTER)
    // ============================================================

    /** Create the board container and initial image. */
    private JPanel buildBoardPanel() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBorder(new EmptyBorder(4, 4, 4, 4));
        panel.setBackground(Color.WHITE);

        boardImageLabel = new JLabel(loadIcon("qtboard.jpg", 640, 360));
        boardImageLabel.setHorizontalAlignment(SwingConstants.CENTER);
        boardImageLabel.setBorder(BorderFactory.createTitledBorder("Quantum Circuit - Game Progress"));

        panel.add(boardImageLabel, BorderLayout.CENTER);
        return panel;
    }

    /** Swap the board image based on model’s progress index. */
    public void updateBoardImage() {
        if (boardImageLabel != null && controller != null) {
            QTouchModel m = controller.getModel();

            String imageName = switch (m.getBall()) {
                case ZERO    -> "qtboard0.jpg";
                case ONE     -> "qtboard1.jpg";
                case PLUS    -> "qtboardP.jpg";
                case MINUS   -> "qtboardM.jpg";
                case I       -> "qtboardI.jpg";
                case MINUS_I -> "qtboardJ.jpg";  // or "qtboardB.jpg" depending on your preferred color
            };

            boardImageLabel.setIcon(loadIcon(imageName, 640, 360));
            boardImageLabel.repaint();
        }
    }


    // ============================================================
    // CONTROLS (SOUTH) + STATUS BAR
    // ============================================================

    /**
     * Build the footer controls:
     * - Draw pile (left)
     * - Current player, dice value, Play/Roll/Draw (center)
     * - Timer and Discard pile (right)
     * - Status bar (bottom)
     */
    private JPanel buildControls() {
        JPanel footerPanel = new JPanel(new BorderLayout(10, 10));
        footerPanel.setBorder(BorderFactory.createEmptyBorder(10, 20, 10, 20));

        JPanel wrapperPanel = new JPanel(new BorderLayout());
        wrapperPanel.setBorder(BorderFactory.createTitledBorder(
                BorderFactory.createLineBorder(Color.GRAY, 1),
                msg("footer.title", "Game Controls")
        ));

        JPanel centerControls = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.fill = GridBagConstraints.NONE;
        gbc.anchor = GridBagConstraints.CENTER;
        gbc.gridy = 0;

        // --- Left: Draw pile ---
        JPanel drawPanel = new JPanel(new BorderLayout(0, 5));
        JLabel drawImage = new JLabel(loadIcon("qtcard0.jpg", 80, 120));
        drawPileLabel = new JLabel("Draw Pile (44 cards)", SwingConstants.CENTER);
        drawPileLabel.setFont(drawPileLabel.getFont().deriveFont(Font.PLAIN, 11f));
        drawPanel.add(drawImage, BorderLayout.CENTER);
        drawPanel.add(drawPileLabel, BorderLayout.SOUTH);
        gbc.gridx = 0;
        gbc.insets = new Insets(0, 20, 0, 20);
        centerControls.add(drawPanel, gbc);

        // --- Center: Player / Dice / Actions ---
        JPanel dicePanel = new JPanel();
        dicePanel.setLayout(new BoxLayout(dicePanel, BoxLayout.Y_AXIS));

        // Current player block
        JPanel playerBorderPanel = new JPanel(new FlowLayout(FlowLayout.CENTER));
        currentPlayerLabel = new JLabel(msg("play.PlayerCT", "Current Player: ") + currentPlayerTurn);
        playerBorderPanel.add(currentPlayerLabel);
        playerBorderPanel.setBorder(BorderFactory.createTitledBorder("Player"));

        // Dice value label (big font) — controller updates this via setDiceRoll()
        JLabel diceValue = new JLabel("0", SwingConstants.CENTER);
        diceValue.setFont(diceValue.getFont().deriveFont(Font.BOLD, 26f));
        diceValue.setAlignmentX(Component.CENTER_ALIGNMENT);

        // Actions: Play / Roll / Draw
        JPanel rollBorderPanel = new JPanel(new FlowLayout(FlowLayout.CENTER));

        playButton = new JButton("Play");
        playButton.setActionCommand("START_GAME"); // controller handles START_GAME

        rollButton = new JButton(msg("play.roll", "Roll Dice"));
        rollButton.setActionCommand("ROLL_DICE");

        drawButton = new JButton("Draw Card");
        drawButton.setActionCommand("DRAW_CARD");

        // Disabled until Play is clicked (controller may re-enable)
        rollButton.setEnabled(false);
        drawButton.setEnabled(false);

        rollBorderPanel.add(playButton);
        rollBorderPanel.add(rollButton);
        rollBorderPanel.add(drawButton);
        rollBorderPanel.setBorder(BorderFactory.createTitledBorder("Actions"));

        dicePanel.add(playerBorderPanel);
        dicePanel.add(Box.createVerticalStrut(5));
        dicePanel.add(diceValue);
        dicePanel.add(Box.createVerticalStrut(5));
        dicePanel.add(rollBorderPanel);

        gbc.gridx = 1;
        centerControls.add(dicePanel, gbc);

        // --- Timer (under actions) ---
        JPanel timerBorderPanel = new JPanel(new FlowLayout(FlowLayout.CENTER));
        timerLabel = new JLabel("Time: 30s", SwingConstants.CENTER);
        timerLabel.setFont(timerLabel.getFont().deriveFont(Font.BOLD, 14f));
        timerLabel.setForeground(Color.BLACK);
        timerBorderPanel.add(timerLabel);
        timerBorderPanel.setBorder(BorderFactory.createTitledBorder("Timer"));
        dicePanel.add(timerBorderPanel);
        dicePanel.add(Box.createVerticalStrut(5));

        // --- Right: Discard pile ---
        JPanel discardPanel = new JPanel(new BorderLayout(0, 5));
        discardPileImage = new JLabel(loadIcon("qtcardX.jpg", 80, 120));
        discardPileLabel = new JLabel("Discard Pile (0 cards)", SwingConstants.CENTER);
        discardPileLabel.setFont(discardPileLabel.getFont().deriveFont(Font.PLAIN, 11f));
        discardPanel.add(discardPileImage, BorderLayout.CENTER);
        discardPanel.add(discardPileLabel, BorderLayout.SOUTH);
        gbc.gridx = 2;
        centerControls.add(discardPanel, gbc);

        // --- Status bar ---
        statusBar = new JLabel(msg("status.ready", "Ready - Click cards to play them!"));
        statusBar.setBorder(BorderFactory.createEmptyBorder(5, 5, 5, 5));

        // Compose wrapper
        wrapperPanel.add(centerControls, BorderLayout.CENTER);
        wrapperPanel.add(statusBar, BorderLayout.SOUTH);
        footerPanel.add(wrapperPanel, BorderLayout.CENTER);

        return footerPanel;
    }

    // ============================================================
    // THEMING / FRAME / HELPERS
    // ============================================================

    /** Tint tree with theme colors and avoid overwriting custom name colors. */
    public void applyTheme() {
        Color bg = currentTheme.background;
        Color fg = currentTheme.foreground;
        Color compBg = currentTheme.componentBackground;

        getContentPane().setBackground(bg);
        tintTree(getContentPane(), bg, fg, compBg);

        // keep custom player name colors intact
        if (leftNameLabel != null) leftNameLabel.setForeground(player1NameColor);
        if (rightNameLabel != null) rightNameLabel.setForeground(player2NameColor);

        if (statusBar != null) {
            statusBar.setBackground(bg);
            statusBar.setForeground(fg);
        }

        repaint();
    }

    /** Recursively apply colors based on component types. */
    private void tintTree(Container c, Color bg, Color fg, Color compBg) {
        for (Component comp : c.getComponents()) {
            if (comp instanceof JPanel) {
                comp.setBackground(bg);
            } else if (comp instanceof JButton) {
                comp.setBackground(compBg);
                comp.setForeground(fg);
            } else if (comp instanceof JLabel lbl) {
                if (lbl != leftNameLabel && lbl != rightNameLabel) {
                    lbl.setForeground(fg);
                }
            }
            if (comp instanceof Container) {
                tintTree((Container) comp, bg, fg, compBg);
            }
        }
    }

    /** Highlight the active player wrapper with a bold red border. */
    private void updatePlayerHighlight() {
        Border activeBorder = BorderFactory.createLineBorder(Color.RED, 4, true);
        Border inactiveBorder = BorderFactory.createLineBorder(Color.GRAY, 1, true);

        if (leftPlayerPanelWrapper != null && rightPlayerPanelWrapper != null) {
            if (currentPlayerTurn == 1) {
                leftPlayerPanelWrapper.setBorder(activeBorder);
                rightPlayerPanelWrapper.setBorder(inactiveBorder);
            } else {
                leftPlayerPanelWrapper.setBorder(inactiveBorder);
                rightPlayerPanelWrapper.setBorder(activeBorder);
            }
        }

        revalidate();
        repaint();
    }

    /** Basic frame setup + icon + on-resize repaint. */
    private void wireEvents() {
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        addComponentListener(new ComponentAdapter() {
            @Override public void componentResized(ComponentEvent e) {
                revalidate(); repaint();
            }
        });
    }

    /** Setup frame window properties and show. */
    private void setupFrame() {
        setTitle(msg("app.title", "QTouch - Quantum Gate Simulator") + " - MVC Version");
        setResizable(true);
        setMinimumSize(new Dimension(1000, 650));
        try {
            java.net.URL u = getClass().getResource("/images/qtboard0.jpg");
            if (u != null) setIconImage(new ImageIcon(u).getImage());
        } catch (Exception ignore) { }
        pack();
        setLocationRelativeTo(null);
        setVisible(true);
    }

    /** Load an image from resources or /images folder with scale; fallback to generated bitmap. */
    private ImageIcon loadIcon(String name, int w, int h) {
        if (name == null || name.trim().isEmpty()) {
            System.out.println("Warning: loadIcon called with null/empty name");
            return createFallbackIcon(w, h, "Missing");
        }
        try {
            java.net.URL url = getClass().getResource("/images/" + name);
            if (url != null) {
                Image img = new ImageIcon(url).getImage().getScaledInstance(w, h, Image.SCALE_SMOOTH);
                return new ImageIcon(img);
            }
        } catch (Exception e) {
            System.out.println("Error loading resource: " + name + " - " + e.getMessage());
        }
        try {
            java.io.File f = new java.io.File("images/" + name);
            if (f.exists()) {
                Image img = new ImageIcon(f.getAbsolutePath()).getImage().getScaledInstance(w, h, Image.SCALE_SMOOTH);
                return new ImageIcon(img);
            } else {
                System.out.println("File not found: images/" + name);
            }
        } catch (Exception e) {
            System.out.println("Error loading file: " + name + " - " + e.getMessage());
        }
        return createFallbackIcon(w, h, name);
    }

    /** Generate a simple gray placeholder image if asset is missing. */
    private ImageIcon createFallbackIcon(int w, int h, String label) {
        BufferedImage image = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g2d = image.createGraphics();
        g2d.setColor(Color.LIGHT_GRAY); g2d.fillRect(0, 0, w, h);
        g2d.setColor(Color.DARK_GRAY);  g2d.drawRect(0, 0, w - 1, h - 1);
        g2d.setColor(Color.BLACK);      g2d.setFont(new Font("Arial", Font.BOLD, 12));
        String displayText = label != null ? label.substring(0, Math.min(5, label.length())) : "Card";
        g2d.drawString(displayText, w / 2 - 15, h / 2);
        g2d.dispose();
        return new ImageIcon(image);
    }

    // ============================================================
    // PUBLIC API FOR CONTROLLER
    // ============================================================

    /** Update bottom status bar text. */
    public void updateStatus(String message) {
        if (statusBar != null) statusBar.setText(message);
    }

    /** Update both scores and tint leader color; also post a status summary. */
    public void updateScores(int player1Score, int player2Score) {
        if (leftScoreLabel != null) {
            leftScoreLabel.setText(String.valueOf(player1Score));
            leftScoreLabel.setForeground(player1Score > player2Score ? Color.GREEN :
                                         player1Score < player2Score ? Color.RED : Color.BLUE);
        }
        if (rightScoreLabel != null) {
            rightScoreLabel.setText(String.valueOf(player2Score));
            rightScoreLabel.setForeground(player2Score > player1Score ? Color.GREEN :
                                          player2Score < player1Score ? Color.RED : Color.BLUE);
        }
        String scoreStatus = (player1Score > player2Score) ? "Player 1 is winning! "
                           : (player2Score > player1Score) ? "Player 2 is winning! "
                           : "Scores are tied! ";
        updateStatus(scoreStatus + "Scores: P1=" + player1Score + " | P2=" + player2Score);
    }

    /** About dialog (static content + i18n titles). */
    public void showAboutDialog() {
        String title = msg("help.about.title", "About QTouch");
        String creators = msg("about.creators", "Creators: Nissen And Ibrahim");
        String version = msg("app.version", "Version 2.0");
        String html = "<html><h2 style='margin:0;padding:0'>" +
                msg("app.title", "QTouch - Quantum Gate Simulator") +
                "</h2><p style='margin-top:6px'>" + creators + "<br>" +
                msg("about.course", "Algonquin College - CST8221 (JAP)") + "<br>" +
                version + "</p></html>";
        JLabel content = new JLabel(html);
        content.applyComponentOrientation(getComponentOrientation());
        JOptionPane.showMessageDialog(this, content, title, JOptionPane.INFORMATION_MESSAGE);
    }

    /** Prompt for card count (model will further validate via setNumCards). */
    public int showCardConfigDialog() {
        String input = JOptionPane.showInputDialog(
                this, "Enter the number of cards for each player:",
                "Card Configuration", JOptionPane.QUESTION_MESSAGE
        );
        if (input != null && !input.trim().isEmpty()) {
            try {
                int cards = Integer.parseInt(input.trim());
                if (cards > 0 && cards <= QTouchModel.MAX_NUM_CARDS) return cards;
                JOptionPane.showMessageDialog(this,
                        "Please enter a number between 1 and " + QTouchModel.MAX_NUM_CARDS,
                        "Invalid Input", JOptionPane.WARNING_MESSAGE);
            } catch (NumberFormatException e) {
                JOptionPane.showMessageDialog(this, "Invalid number format.", "Error",
                        JOptionPane.ERROR_MESSAGE);
            }
        }
        return -1;
    }

    /** Rebuild both player panels after card-count or hand changes. */
    public void refreshCardPanels(int newCardCount) {
        this.numCards = newCardCount;

        int currentPlayerBeforeRefresh = currentPlayerTurn;

        if (leftPlayerPanelWrapper != null) {
            leftPlayerPanelWrapper.removeAll();
            leftPlayerPanelWrapper.add(buildPlayerPanel("Player 1", "TAYLOR.jpg", true), BorderLayout.CENTER);
        }
        if (rightPlayerPanelWrapper != null) {
            rightPlayerPanelWrapper.removeAll();
            rightPlayerPanelWrapper.add(buildPlayerPanel("Player 2", "RYAN.jpg", false), BorderLayout.CENTER);
        }

        this.currentPlayerTurn = currentPlayerBeforeRefresh;
        updatePlayerHighlight();

        applyTheme(); // retint new components

        if (controller != null) controller.wireAllEventHandlers();

        revalidate();
        repaint();

        if (controller != null) {
            updateStatus("Player " + controller.getModel().getCurrentPlayer() + "'s turn");
        }
    }

    /** Swap language and rebuild all UI (controller must rewire afterwards). */
    public void switchLanguage(Locale locale) {
        currentLocale = locale;
        loadBundle();
        setTitle(msg("app.title", "QTouch - Quantum Gate Simulator"));
        this.menuBar = buildMenuBar();
        setJMenuBar(this.menuBar);

        getContentPane().removeAll();
        buildLayout();
        applyTheme();
        applyOrientation();

        if (controller != null) controller.wireAllEventHandlers();

        revalidate();
        repaint();
    }

    /** Apply RTL/LTR orientation after locale change. */
    private void applyOrientation() {
        boolean isRTL = currentLocale.getLanguage().equals("ar") || currentLocale.getLanguage().equals("he");
        ComponentOrientation orientation = isRTL ? ComponentOrientation.RIGHT_TO_LEFT : ComponentOrientation.LEFT_TO_RIGHT;
        getRootPane().applyComponentOrientation(orientation);
        for (Component comp : getContentPane().getComponents()) comp.applyComponentOrientation(orientation);
    }

    /** Switch L&F then refresh whole tree and rewire actions. */
    public void setLookAndFeel(String lafClass) {
        try {
            UIManager.setLookAndFeel(lafClass);
            SwingUtilities.updateComponentTreeUI(this);
            if (controller != null) controller.wireAllEventHandlers();
            pack();
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this,
                    "Failed to change Look & Feel:\n" + lafClass + "\n" + ex.getMessage(),
                    "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    /** Change color theme and repaint. */
    public void changeTheme(ColorTheme theme) {
        currentTheme = theme;
        applyTheme();
        if (controller != null) controller.wireAllEventHandlers();
        revalidate();
        repaint();
    }

    /** Update timer text + color coding for urgency. */
    public void updateTimerDisplay(int secondsRemaining) {
        if (timerLabel != null) {
            timerLabel.setText("Time: " + secondsRemaining + "s");
            if (secondsRemaining <= 10) {
                timerLabel.setForeground(Color.RED);
                timerLabel.setFont(timerLabel.getFont().deriveFont(Font.BOLD));
            } else if (secondsRemaining <= 20) {
                timerLabel.setForeground(Color.ORANGE);
            } else {
                timerLabel.setForeground(Color.BLACK);
            }
        }
    }

    /** Provide menu bar back to controller for wiring. */
    public JMenuBar getMenuBarComponent() { return this.menuBar; }

    /** Called by controller after a dice roll to show the number. */
    public void setDiceRoll(int roll) {
        if (statusBar != null) updateStatus("Dice Rolled: " + roll);

        // Find the large diceValue label and update it (font size heuristic)
        for (Component comp : getContentPane().getComponents()) {
            if (comp instanceof JPanel) updateDiceValueLabel((JPanel) comp, roll);
        }
    }

    /** Depth-first search for the big dice label and update its text. */
    private void updateDiceValueLabel(Container container, int roll) {
        for (Component comp : container.getComponents()) {
            if (comp instanceof JLabel label) {
                if (label.getFont().getSize() >= 26) { // our dice label uses 26f font
                    label.setText(String.valueOf(roll));
                    return;
                }
            } else if (comp instanceof Container) {
                updateDiceValueLabel((Container) comp, roll);
            }
        }
    }

    /** Controller hook (must be called before building dynamic card grids). */
    public void setController(QTouchController controller) { this.controller = controller; }

    /** Optional helper to update any “Touchdown” text in panels (if present). */
    public void updateTouchDown(int player, int value) {
        JPanel wrapper = (player == 1) ? leftPlayerPanelWrapper : rightPlayerPanelWrapper;
        if (wrapper != null) {
            for (Component comp : wrapper.getComponents()) {
                if (comp instanceof JPanel panel) {
                    for (Component inner : panel.getComponents()) {
                        if (inner instanceof JLabel label && label.getText().startsWith("Touchdown")) {
                            label.setText("Touchdown: " + value);
                            break;
                        }
                    }
                }
            }
        }
    }

    /** Keep our turn label and border highlight in sync with model. */
    public void setCurrentPlayer(int playerNumber) {
        this.currentPlayerTurn = playerNumber;
        if (currentPlayerLabel != null) currentPlayerLabel.setText("Current Player: " + playerNumber);
        updatePlayerHighlight();
    }

    /** Quick visual feedback on card play, then update board. */
    public void highlightPlayerAction(int player, String cardType) {
        JPanel playerPanel = (player == 1) ? leftPlayerPanelWrapper : rightPlayerPanelWrapper;
        if (playerPanel != null) {
            Color originalColor = playerPanel.getBackground();
            Color flashColor = (player == 1) ? new Color(255, 200, 200) : new Color(200, 200, 255);
            playerPanel.setBackground(flashColor);
            Timer t = new Timer(500, e -> playerPanel.setBackground(originalColor));
            t.setRepeats(false);
            t.start();
        }
        updateBoardImage();
    }

    /** Update pile counts and top-of-discard image. */
    public void updatePileDisplays() {
        if (controller != null && drawPileLabel != null && discardPileLabel != null) {
            QTouchModel model = controller.getModel();
            drawPileLabel.setText("Draw Pile (" + model.getDrawPileSize() + " cards)");
            discardPileLabel.setText("Discard Pile (" + model.getDiscardPileSize() + " cards)");

            String topCard = model.getTopDiscardCard();
            if (discardPileImage != null) {
                String imageName = (topCard == null || topCard.isEmpty())
                        ? "qtcardZ.jpg"
                        : "qtcard" + topCard + ".jpg";
                if (!checkImageExists(imageName)) imageName = "qtcardZ.jpg";
                discardPileImage.setIcon(loadIcon(imageName, 80, 120));
                discardPileImage.repaint();
            }
        }
    }

    /** Check for image presence either on classpath or as loose file. */
    private boolean checkImageExists(String imageName) {
        try {
            java.net.URL url = getClass().getResource("/images/" + imageName);
            if (url != null) return true;
            java.io.File f = new java.io.File("images/" + imageName);
            return f.exists();
        } catch (Exception e) {
            return false;
        }
    }

    /** Generic invalid-move dialog. */
    public void showInvalidMoveMessage(String message) {
        JOptionPane.showMessageDialog(this, message, "Invalid Move", JOptionPane.WARNING_MESSAGE);
    }

    // ============================================================
    // PLAYER NAME/COLOR UTILITIES
    // ============================================================

    /** Simple holder for player settings. */
    public static class PlayerSettings {
        public final String name;
        public final Color color;
        public PlayerSettings(String name, Color color) { this.name = name; this.color = color; }
    }

    /** Prompt user to change player name and color (Cancel returns null). */
    public PlayerSettings promptPlayerSettings(int player) {
        String currentName = (player == 1) ? player1Name : player2Name;
        Color currentColor = (player == 1) ? player1NameColor : player2NameColor;

        String name = JOptionPane.showInputDialog(this, "Enter name for Player " + player + ":", currentName);
        if (name == null || name.trim().isEmpty()) return null;

        Color chosen = JColorChooser.showDialog(this, "Choose name color (Player " + player + ")", currentColor);
        if (chosen == null) chosen = currentColor;

        return new PlayerSettings(name.trim(), chosen);
    }

    /** Apply player name/color immediately (also survives rebuilds). */
    public void setPlayerNameAndColor(int player, String name, Color color) {
        if (player == 1) {
            player1Name = name;
            player1NameColor = color;
            if (leftNameLabel != null) {
                leftNameLabel.setText(player1Name);
                leftNameLabel.setForeground(player1NameColor);
            }
        } else {
            player2Name = name;
            player2NameColor = color;
            if (rightNameLabel != null) {
                rightNameLabel.setText(player2Name);
                rightNameLabel.setForeground(player2NameColor);
            }
        }
        revalidate();
        repaint();
    }

    // ============================================================
    // ACTION BUTTON CONTROL (REQUIRED FOR: "don’t work until Play")
    // ============================================================

    /**
     * Enable/disable Roll Dice and Draw Card.
     * (Play is always enabled so users can start a new round.)
     */
    public void setActionButtonsEnabled(boolean enabled) {
        if (rollButton != null) rollButton.setEnabled(enabled);
        if (drawButton != null) drawButton.setEnabled(enabled);
    }

    // Optional getters if the controller ever needs direct refs
    public JButton getPlayButton() { return playButton; }
    public JButton getRollButton() { return rollButton; }
    public JButton getDrawButton() { return drawButton; }
}
