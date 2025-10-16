import javax.swing.*;
import javax.swing.border.LineBorder;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.util.Random;

public class GameApp extends JFrame {
    // Your existing backend
    private Login login;
    private String currentEmail;

    // Views
    private JPanel mainPanel;
    private CardLayout cards;

    // Login UI
    private JTextField emailField, nameField;
    private JPasswordField passField;
    private JLabel nameLbl;

    // Game UI
    private JPanel boardPanel, topBar;
    private JButton[][] boardBtns;
    private int[][] chessboard;       // 0 = unvisited, 1 = visited
    private int rowpos, colpos;       // current knight position
    private int movesPlayed = 0;
    private int score = 0;
    private Timer timer;
    private long startTime;
    private final long timeLimitMillis = 300_000; // 5 minutes

    private JLabel timeLbl, scoreLbl, movesLbl;

    // Valid moves (exact arrays logic)
    private final int[][] validMoves = new int[8][2];
    private int validCount = 0;

    // Foreshadowing toggle
    private boolean hintsVisible = false;

    // Colors
    private static final Color LIGHT = Color.WHITE;
    private static final Color DARK = Color.BLACK;
    private static final Color HINT_DOT = new Color(46, 204, 113); // green dot
    private static final Color HINT_BORDER = new Color(39, 174, 96);
    private static final Color CURRENT = new Color(255, 215, 0);    // knight square

    public GameApp() {
        login = new Login();
        login.initializedemousers();

        setTitle("♞ Knight's Tour");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(920, 740);
        setLocationRelativeTo(null);

        cards = new CardLayout();
        mainPanel = new JPanel(cards);

        mainPanel.add(createLoginView(), "LOGIN");
        mainPanel.add(createGameView(), "GAME");

        add(mainPanel);
        cards.show(mainPanel, "LOGIN");
        setVisible(true);
    }

    // -------------------- LOGIN VIEW --------------------
    private JPanel createLoginView() {
        GradientBackground panel = new GradientBackground(Color.decode("#2C3E50"), Color.decode("#34495E"));
        panel.setLayout(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(10, 20, 10, 20);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        JLabel title = new JLabel("♞ KNIGHT'S TOUR LOGIN");
        title.setFont(new Font("Arial", Font.BOLD, 28));
        title.setForeground(Color.WHITE);
        gbc.gridy = 0; panel.add(title, gbc);

        JLabel demo = new JLabel("Demo: Email = 1, Password = 123", SwingConstants.CENTER);
        demo.setForeground(Color.LIGHT_GRAY);
        gbc.gridy = 1; panel.add(demo, gbc);

        gbc.gridy = 2; panel.add(new JLabel("Email:"), gbc);
        emailField = new JTextField(16);
        gbc.gridy = 3; panel.add(emailField, gbc);

        gbc.gridy = 4; panel.add(new JLabel("Password:"), gbc);
        passField = new JPasswordField(16);
        gbc.gridy = 5; panel.add(passField, gbc);

        nameLbl = new JLabel("Name:");
        nameLbl.setVisible(false);
        nameField = new JTextField(16);
        nameField.setVisible(false);
        gbc.gridy = 6; panel.add(nameLbl, gbc);
        gbc.gridy = 7; panel.add(nameField, gbc);

        JPanel btns = new JPanel(new FlowLayout());
        btns.setOpaque(false);

        JButton loginBtn = styledBtn("LOGIN", new Color(39, 174, 96));
        loginBtn.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) { doLogin(); }
        });

        JButton regBtn = styledBtn("REGISTER", new Color(52, 152, 219));
        regBtn.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) { toggleRegister(true); }
        });

        JButton regConfirm = styledBtn("CONFIRM REGISTER", new Color(230, 126, 34));
        regConfirm.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) { doRegister(); }
        });

        JButton exitBtn = styledBtn("EXIT", Color.GRAY);
        exitBtn.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) { System.exit(0); }
        });

        btns.add(loginBtn);
        btns.add(regBtn);
        btns.add(regConfirm);
        btns.add(exitBtn);

        gbc.gridy = 8; panel.add(btns, gbc);
        return panel;
    }

    private void toggleRegister(boolean show) {
        nameLbl.setVisible(show);
        nameField.setVisible(show);
    }

    private void doLogin() {
        String email = emailField.getText();
        String pass = new String(passField.getPassword());
        if (email.isEmpty() || pass.isEmpty()) return;

        boolean found = false;
        for (int i = 0; i < login.userlist.size(); i++) {
            if (login.userlist.get(i).getemail().equals(email) &&
                    login.userlist.get(i).getpassword().equals(pass)) {
                JOptionPane.showMessageDialog(this, "Welcome " + login.userlist.get(i).getname());
                login.loginstatus = true;
                currentEmail = email;
                found = true;
                break;
            }
        }

        if (found) {
            cards.show(mainPanel, "GAME");
            startGame();
        } else {
            Object[] options = {"Retry", "Register", "Exit"};
            int ch = JOptionPane.showOptionDialog(this, "Login Unsuccessful", "Options",
                    JOptionPane.DEFAULT_OPTION, JOptionPane.ERROR_MESSAGE, null, options, options[0]);
            if (ch == 1) toggleRegister(true);
            else if (ch == 2) System.exit(0);
            else { emailField.setText(""); passField.setText(""); }
        }
    }

    private void doRegister() {
        String name = nameField.getText();
        String email = emailField.getText();
        String pass = new String(passField.getPassword());
        if (name.isEmpty() || email.isEmpty() || pass.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Please fill all fields!");
            return;
        }

        for (int i = 0; i < login.userlist.size(); i++) {
            if (login.userlist.get(i).getemail().equals(email)) {
                JOptionPane.showMessageDialog(this, "Userid already exists, try again");
                return;
            }
        }
        login.userlist.add(new Users(name, email, pass, 0));
        JOptionPane.showMessageDialog(this, "User Successfully added\nSuccessfully Registered");
        toggleRegister(false);
        doLogin(); // auto-login
    }

    // -------------------- GAME VIEW --------------------
    private JPanel createGameView() {
        JPanel container = new JPanel(new BorderLayout());

        // Header/Stats
        topBar = new JPanel() {
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D g2 = (Graphics2D) g;
                GradientPaint gp = new GradientPaint(0, 0, new Color(52, 73, 94), getWidth(), 0, new Color(44, 62, 80));
                g2.setPaint(gp);
                g2.fillRect(0, 0, getWidth(), getHeight());
            }
        };
        topBar.setPreferredSize(new Dimension(0, 70));
        topBar.setLayout(new FlowLayout(FlowLayout.CENTER, 40, 15));

        timeLbl = labelStat("Time: 05:00");
        scoreLbl = labelStat("Score: 0");
        movesLbl = labelStat("Moves: 0");

        JButton restartBtn = styledBtn("RESTART", new Color(155, 89, 182));
        restartBtn.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) { restartGame(); }
        });

        JButton exitBtn = styledBtn("EXIT", new Color(231, 76, 60));
        exitBtn.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                saveScore();
                dispose();
                System.exit(0);
            }
        });

        topBar.add(timeLbl);
        topBar.add(scoreLbl);
        topBar.add(movesLbl);
        topBar.add(restartBtn);
        topBar.add(exitBtn);

        // Board
        boardPanel = new JPanel(new GridLayout(8, 8));
        boardPanel.setBorder(new LineBorder(Color.DARK_GRAY, 2));
        boardBtns = new JButton[8][8];

        for (int r = 0; r < 8; r++) {
            for (int c = 0; c < 8; c++) {
                final int rr = r, cc = c;
                JButton b = new JButton("");
                b.setFont(new Font("Dialog", Font.BOLD, 26));
                b.setFocusPainted(false);
                b.setBorderPainted(false);
                b.setOpaque(true);
                b.setBackground(((r + c) % 2 == 0) ? LIGHT : DARK);
                b.setForeground(((r + c) % 2 == 0) ? Color.BLACK : Color.WHITE);
                // Keep all squares clickable so clicking anywhere can toggle hints
                b.addActionListener(new ActionListener() {
                    public void actionPerformed(ActionEvent e) {
                        handleSquareClick(rr, cc);
                    }
                });
                boardBtns[r][c] = b;
                boardPanel.add(b);
            }
        }

        container.add(topBar, BorderLayout.NORTH);
        container.add(boardPanel, BorderLayout.CENTER);

        return container;
    }

    private void startGame() {
        Random rand = new Random();
        chessboard = new int[8][8];
        movesPlayed = 0;
        score = 0;
        hintsVisible = false; // start with no hints shown

        rowpos = rand.nextInt(8);
        colpos = rand.nextInt(8);
        chessboard[rowpos][colpos] = 1;

        startTime = System.currentTimeMillis();
        if (timer != null) timer.stop();
        timer = new Timer(1000, new ActionListener() { public void actionPerformed(ActionEvent e) { tick(); }});
        timer.start();

        drawBoard();       // draw base board (no hints)
        computeValidMoves(); // prepare next hints
        updateStats();
    }

    private void restartGame() {
        int confirm = JOptionPane.showConfirmDialog(this, "Restart the game?", "Confirm", JOptionPane.YES_NO_OPTION);
        if (confirm == JOptionPane.YES_OPTION) startGame();
    }

    private JLabel labelStat(String text) {
        JLabel l = new JLabel(text);
        l.setForeground(Color.WHITE);
        l.setFont(new Font("Arial", Font.BOLD, 18));
        return l;
    }

    private void tick() {
        long elapsed = System.currentTimeMillis() - startTime;
        if (elapsed >= timeLimitMillis) {
            endGame("⏰ TIME'S UP! Final Score: " + score);
            return;
        }
        long remaining = (timeLimitMillis - elapsed) / 1000;
        int min = (int) (remaining / 60);
        int sec = (int) (remaining % 60);
        timeLbl.setText(String.format("Time: %02d:%02d", min, sec));
        updateStats();
    }

    // Draw board (no hints)
    private void drawBoard() {
        for (int r = 0; r < 8; r++) {
            for (int c = 0; c < 8; c++) {
                JButton b = boardBtns[r][c];
                Color base = ((r + c) % 2 == 0) ? LIGHT : DARK;
                b.setBackground(base);
                b.setForeground(base == LIGHT ? Color.BLACK : Color.WHITE);
                b.setBorder(null);
                b.setText("");

                if (chessboard[r][c] == 1) {
                    if (r == rowpos && c == colpos) {
                        b.setText("♞");
                        b.setBackground(CURRENT);
                        b.setForeground(Color.BLACK);
                    } else {
                        // show a subtle small dot on visited squares
                        b.setText("•");
                        b.setForeground(base == LIGHT ? new Color(120, 120, 120) : new Color(200, 200, 200));
                    }
                }
            }
        }
    }

    // Compute valid moves from current knight position
    private void computeValidMoves() {
        int[] LR = {2, 1, -1, -2, -2, -1, 1, 2};
        int[] UP = {1, 2, 2, 1, -1, -2, -2, -1};
        validCount = 0;
        for (int k = 0; k < 8; k++) {
            int nr = rowpos + LR[k];
            int nc = colpos + UP[k];
            if (nr >= 0 && nr < 8 && nc >= 0 && nc < 8 && chessboard[nr][nc] == 0) {
                validMoves[validCount][0] = nr;
                validMoves[validCount][1] = nc;
                validCount++;
            }
        }
    }

    // Show foreshadowing (green dots + border) on valid squares
    private void showHints() {
        if (validCount == 0) {
            endGame("No more valid moves. Game over.");
            return;
        }
        for (int i = 0; i < validCount; i++) {
            int vr = validMoves[i][0];
            int vc = validMoves[i][1];
            JButton b = boardBtns[vr][vc];
            // draw a green dot like chess apps
            b.setText("●");
            b.setForeground(HINT_DOT);
            b.setBorder(new LineBorder(HINT_BORDER, 3, true));
        }
        hintsVisible = true;
    }

    // Hide foreshadowing
    private void hideHints() {
        // simply redraw board (clears dots and borders)
        drawBoard();
        hintsVisible = false;
    }

    // Click behavior:
    // - Click knight: toggle hints on/off
    // - Click anywhere else: if hints visible and it's a valid target -> move; otherwise toggle hints
    private void handleSquareClick(int r, int c) {
        // Click on current knight square => toggle hints
        if (r == rowpos && c == colpos) {
            if (hintsVisible) hideHints();
            else { drawBoard(); computeValidMoves(); showHints(); }
            return;
        }

        // If hints are visible and clicked a valid target -> make the move
        if (hintsVisible && isValidTarget(r, c)) {
            makeMoveTo(r, c);
            return;
        }

        // Otherwise, clicking anywhere toggles hints for convenience
        if (hintsVisible) hideHints();
        else { drawBoard(); computeValidMoves(); showHints(); }
    }

    private boolean isValidTarget(int r, int c) {
        for (int i = 0; i < validCount; i++) {
            if (validMoves[i][0] == r && validMoves[i][1] == c) return true;
        }
        return false;
    }

    private void makeMoveTo(int r, int c) {
        movesPlayed++;
        score = movesPlayed;
        if (movesPlayed == 63) {
            chessboard[r][c] = 1;
            rowpos = r; colpos = c;
            hideHints();
            drawBoard();
            updateStats();
            endGame("Congrats, YOU COMPLETED THE PERFECT KNIGHT's TOUR!");
            return;
        }

        rowpos = r; colpos = c;
        chessboard[rowpos][colpos] = 1;

        // After moving, hide hints; user can click again to show next hints
        hideHints();
        drawBoard();
        computeValidMoves();
        updateStats();
    }

    private void updateStats() {
        scoreLbl.setText("Score: " + score);
        movesLbl.setText("Moves: " + movesPlayed);
    }

    private void endGame(String msg) {
        if (timer != null) timer.stop();
        JOptionPane.showMessageDialog(this, msg);
        saveScore();
        int again = JOptionPane.showConfirmDialog(this, "Play again?", "Game Over", JOptionPane.YES_NO_OPTION);
        if (again == JOptionPane.YES_OPTION) {
            startGame();
        } else {
            dispose();
        }
    }

    private void saveScore() {
        Users user = null;
        for (Users u : login.userlist) {
            if (u.getemail().equals(currentEmail)) { user = u; break; }
        }
        if (user != null && score > user.getScore()) {
            user.setScore(score);
            JOptionPane.showMessageDialog(this, "🏆 New high score saved!");
        }
    }

    private JButton styledBtn(String text, Color bg) {
        JButton btn = new JButton(text);
        btn.setForeground(Color.WHITE);
        btn.setBackground(bg);
        btn.setFocusPainted(false);
        btn.setBorderPainted(false);
        btn.setFont(new Font("Arial", Font.BOLD, 12));
        btn.setCursor(new Cursor(Cursor.HAND_CURSOR));
        btn.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mouseEntered(java.awt.event.MouseEvent e) { btn.setBackground(bg.brighter()); }
            public void mouseExited(java.awt.event.MouseEvent e) { btn.setBackground(bg); }
        });
        return btn;
    }

    // Gradient background panel for login
    class GradientBackground extends JPanel {
        private final Color start, end;
        public GradientBackground(Color s, Color e) { start = s; end = e; }
        @Override protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g;
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            GradientPaint gp = new GradientPaint(0, 0, start, 0, getHeight(), end);
            g2.setPaint(gp);
            g2.fillRect(0, 0, getWidth(), getHeight());
        }
    }
}