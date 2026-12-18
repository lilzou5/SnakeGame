import javax.sound.sampled.*;
import javax.swing.*;
import javax.swing.Timer;
import java.awt.*;
import java.awt.event.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.List;

public class SnakeGame extends JPanel implements ActionListener, KeyListener {

    private static final int CELLS = 25;
    private static final int CELL = 24;
    private static final int SIZE = CELLS * CELL;
    private static final int FOOD_PER_LEVEL = 5;
    private static final Path SCORE_FILE = Paths.get("highscores.txt");

    private enum State { READY, RUNNING, PAUSED, GAME_OVER }

    private final Deque<Point> snake = new ArrayDeque<>();
    private final Set<Point> obstacles = new HashSet<>();
    private final Random rnd = new Random();
    private final Timer timer;

    private Point food;
    private int dx, dy;
    private int nextDx, nextDy;
    private int score, level, eaten;
    private State state = State.READY;
    private final List<Integer> highScores = new ArrayList<>();

    public SnakeGame() {
        setPreferredSize(new Dimension(SIZE, SIZE + 40));
        setBackground(new Color(0x14161C));
        setFocusable(true);
        addKeyListener(this);
        timer = new Timer(140, this);
        loadHighScores();
        reset();
    }

    private void reset() {
        snake.clear();
        obstacles.clear();
        int mid = CELLS / 2;
        for (int i = 0; i < 3; i++) snake.addLast(new Point(mid - i, mid));
        dx = nextDx = 1; dy = nextDy = 0;
        score = 0; level = 1; eaten = 0;
        timer.setDelay(140);
        placeFood();
    }

    private boolean isFree(Point p) {
        return !snake.contains(p) && !obstacles.contains(p) && !p.equals(food);
    }

    private void placeFood() {
        Point p;
        do { p = new Point(rnd.nextInt(CELLS), rnd.nextInt(CELLS)); }
        while (snake.contains(p) || obstacles.contains(p));
        food = p;
    }

    private void addObstacles(int n) {
        Point head = snake.peekFirst();
        int added = 0, tries = 0;
        while (added < n && tries++ < 500) {
            Point p = new Point(rnd.nextInt(CELLS), rnd.nextInt(CELLS));
            if (Math.abs(p.x - head.x) + Math.abs(p.y - head.y) < 6) continue;
            if (isFree(p)) { obstacles.add(p); added++; }
        }
    }

    // Game loop: called by the Timer every tick
    @Override
    public void actionPerformed(ActionEvent e) {
        if (state != State.RUNNING) return;
        dx = nextDx; dy = nextDy;

        Point head = snake.peekFirst();
        Point nh = new Point(head.x + dx, head.y + dy);

        boolean hitWall = nh.x < 0 || nh.y < 0 || nh.x >= CELLS || nh.y >= CELLS;
        boolean willEat = nh.equals(food);
        if (!willEat) snake.removeLast();
        boolean hitSelf = snake.contains(nh);
        boolean hitObstacle = obstacles.contains(nh);

        if (hitWall || hitSelf || hitObstacle) {
            gameOver();
        } else {
            snake.addFirst(nh);
            if (willEat) {
                score += 10 * level;
                eaten++;
                beep(880, 80);
                if (eaten % FOOD_PER_LEVEL == 0) levelUp();
                placeFood();
            }
        }
        repaint();
    }

    private void levelUp() {
        level++;
        timer.setDelay(Math.max(50, 140 - (level - 1) * 12));
        addObstacles(3);
        beep(1320, 200);
    }

    private void gameOver() {
        state = State.GAME_OVER;
        timer.stop();
        beep(200, 400);
        highScores.add(score);
        highScores.sort(Collections.reverseOrder());
        while (highScores.size() > 5) highScores.remove(highScores.size() - 1);
        saveHighScores();
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g;
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        g2.setColor(new Color(0x1D2029));
        for (int i = 0; i <= CELLS; i++) {
            g2.drawLine(i * CELL, 0, i * CELL, SIZE);
            g2.drawLine(0, i * CELL, SIZE, i * CELL);
        }
        g2.setColor(new Color(0x7F8C8D));
        for (Point o : obstacles) g2.fillRect(o.x * CELL + 1, o.y * CELL + 1, CELL - 2, CELL - 2);

        g2.setColor(new Color(0xFF4757));
        g2.fillOval(food.x * CELL + 3, food.y * CELL + 3, CELL - 6, CELL - 6);

        boolean first = true;
        for (Point p : snake) {
            g2.setColor(first ? new Color(0x2ED573) : new Color(0x1DD1A1));
            g2.fillRoundRect(p.x * CELL + 1, p.y * CELL + 1, CELL - 2, CELL - 2, 8, 8);
            first = false;
        }

        g2.setColor(Color.WHITE);
        g2.setFont(new Font("SansSerif", Font.BOLD, 16));
        int best = highScores.isEmpty() ? 0 : highScores.get(0);
        g2.drawString("Score: " + score + "    Level: " + level + "    Best: " + best, 10, SIZE + 26);

        if (state == State.READY)     overlay(g2, "SNAKE", "Press ENTER to start", null);
        if (state == State.PAUSED)    overlay(g2, "PAUSED", "Press P to resume", null);
        if (state == State.GAME_OVER) overlay(g2, "GAME OVER", "Score: " + score + "  -  ENTER to restart", highScores);
    }

    private void overlay(Graphics2D g2, String title, String sub, List<Integer> scores) {
        g2.setColor(new Color(0, 0, 0, 170));
        g2.fillRect(0, 0, SIZE, SIZE);
        g2.setColor(Color.WHITE);
        g2.setFont(new Font("SansSerif", Font.BOLD, 44));
        center(g2, title, SIZE / 2 - 40);
        g2.setFont(new Font("SansSerif", Font.PLAIN, 18));
        center(g2, sub, SIZE / 2);
        if (scores != null) {
            g2.setFont(new Font("Monospaced", Font.BOLD, 16));
            center(g2, "- High scores -", SIZE / 2 + 40);
            for (int i = 0; i < scores.size(); i++)
                center(g2, (i + 1) + ".  " + scores.get(i), SIZE / 2 + 64 + i * 22);
        }
    }

    private void center(Graphics2D g2, String s, int y) {
        g2.drawString(s, (SIZE - g2.getFontMetrics().stringWidth(s)) / 2, y);
    }

    @Override
    public void keyPressed(KeyEvent e) {
        int k = e.getKeyCode();
        if (k == KeyEvent.VK_ENTER && (state == State.READY || state == State.GAME_OVER)) {
            reset(); state = State.RUNNING; timer.start(); repaint(); return;
        }
        if (k == KeyEvent.VK_P) {
            if (state == State.RUNNING) { state = State.PAUSED; timer.stop(); }
            else if (state == State.PAUSED) { state = State.RUNNING; timer.start(); }
            repaint(); return;
        }
        if ((k == KeyEvent.VK_UP || k == KeyEvent.VK_W) && dy == 0)    { nextDx = 0;  nextDy = -1; }
        if ((k == KeyEvent.VK_DOWN || k == KeyEvent.VK_S) && dy == 0)  { nextDx = 0;  nextDy = 1; }
        if ((k == KeyEvent.VK_LEFT || k == KeyEvent.VK_A) && dx == 0)  { nextDx = -1; nextDy = 0; }
        if ((k == KeyEvent.VK_RIGHT || k == KeyEvent.VK_D) && dx == 0) { nextDx = 1;  nextDy = 0; }
    }
    @Override public void keyReleased(KeyEvent e) { }
    @Override public void keyTyped(KeyEvent e) { }

    private void loadHighScores() {
        try {
            if (Files.exists(SCORE_FILE)) {
                for (String line : Files.readAllLines(SCORE_FILE)) {
                    try { highScores.add(Integer.parseInt(line.trim())); } catch (NumberFormatException ignored) { }
                }
                highScores.sort(Collections.reverseOrder());
            }
        } catch (IOException ignored) { }
    }

    private void saveHighScores() {
        try {
            List<String> lines = new ArrayList<>();
            for (int s : highScores) lines.add(String.valueOf(s));
            Files.write(SCORE_FILE, lines);
        } catch (IOException ignored) { }
    }

    // Sound effect: generates a short beep
    private static void beep(int freq, int ms) {
        new Thread(() -> {
            try {
                float rate = 44100f;
                byte[] buf = new byte[(int) (rate * ms / 1000)];
                for (int i = 0; i < buf.length; i++) {
                    double fade = 1.0 - (double) i / buf.length;
                    buf[i] = (byte) (Math.sin(2 * Math.PI * i * freq / rate) * 60 * fade);
                }
                AudioFormat fmt = new AudioFormat(rate, 8, 1, true, false);
                try (SourceDataLine line = AudioSystem.getSourceDataLine(fmt)) {
                    line.open(fmt);
                    line.start();
                    line.write(buf, 0, buf.length);
                    line.drain();
                }
            } catch (Exception ignored) { }
        }).start();
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            JFrame f = new JFrame("Snake");
            f.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            SnakeGame game = new SnakeGame();
            f.add(game);
            f.pack();
            f.setResizable(false);
            f.setLocationRelativeTo(null);
            f.setVisible(true);
            game.requestFocusInWindow();
        });
    }
}
