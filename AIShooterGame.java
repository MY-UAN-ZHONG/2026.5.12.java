import java.awt.*;
import java.awt.event.*;
import java.util.*;
import java.util.List;
import javax.swing.*;

public class AIShooterGame extends JFrame {
    public AIShooterGame() {
        setTitle("AI Shooter Challenge - 1945 Arcade Style (Full Flow)");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setResizable(false);
        add(new GamePanel());
        pack();
        setLocationRelativeTo(null);
        setVisible(true);
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(AIShooterGame::new);
    }
}

// ==========================================
// 定義遊戲狀態
// ==========================================
enum GameState {
    START, PLAYING, GAME_OVER
}

// ==========================================
// Game Engine & Rendering Panel
// ==========================================
class GamePanel extends JPanel implements Runnable, KeyListener {
    public static final int TILE_SIZE = 40;
    public static final int COLS = 20; 
    public static final int ROWS = 16; 
    public static final int WIDTH = COLS * TILE_SIZE;
    public static final int HEIGHT = ROWS * TILE_SIZE;

    private Thread gameThread;
    private boolean running = false;
    private boolean paused = false;

    // 目前的遊戲狀態 (初始為開始畫面)
    private GameState currentState = GameState.START;

    private Player player;
    private List<Enemy> enemies;
    private List<Bullet> bullets;
    private int[][] gridMap; 

    private int score = 0;
    private int level = 1;
    private int frameCount = 0;
    private Set<Integer> pressedKeys = new HashSet<>();

    public GamePanel() {
        setPreferredSize(new Dimension(WIDTH, HEIGHT));
        setBackground(Color.BLACK);
        setFocusable(true);
        addKeyListener(this);
        
        // 初始化空物件避免 NullPointerException
        enemies = new ArrayList<>();
        bullets = new ArrayList<>();
        gridMap = new int[COLS][ROWS];
        
        startThread();
    }

    // 初始化遊戲數值 (每次重新開始都會呼叫)
    private void initGame() {
        player = new Player(WIDTH / 2, HEIGHT - TILE_SIZE * 2);
        enemies.clear();
        bullets.clear();
        gridMap = new int[COLS][ROWS];
        score = 0;
        level = 1;
        frameCount = 0;
        pressedKeys.clear();
        generateObstacles();
    }

    // 啟動遊戲主迴圈執行緒
    private void startThread() {
        running = true;
        gameThread = new Thread(this);
        gameThread.start();
    }

    private void generateObstacles() {
        Random rand = new Random();
        for (int i = 0; i < 25; i++) {
            int x = rand.nextInt(COLS);
            int y = rand.nextInt(ROWS - 4) + 2; 
            gridMap[x][y] = 1;
        }
    }

    @Override
    public void run() {
        while (running) {
            // 只有在 PLAYING 狀態且未暫停時，才更新遊戲邏輯
            if (currentState == GameState.PLAYING && !paused) {
                update();
            }
            repaint(); // 畫面重繪則是不停執行的
            try {
                Thread.sleep(16); // ~60 FPS
            } catch (InterruptedException e) {
                e.printStackTrace();
            }
        }
    }

    private void update() {
        frameCount++;
        
        player.update(pressedKeys, gridMap);
        
        // 檢查玩家是否死亡，切換至 GAME_OVER 狀態
        if (!player.isAlive()) {
            currentState = GameState.GAME_OVER;
            return;
        }
        
        // 發射三向散彈
        if (pressedKeys.contains(KeyEvent.VK_SPACE) && frameCount % 10 == 0) {
            int bx = player.x + player.width / 2 - 3; 
            int by = player.y;                        
            int bSpeed = 12;                          
            bullets.add(new Bullet(bx, by, -105, bSpeed)); 
            bullets.add(new Bullet(bx, by, -90, bSpeed));  
            bullets.add(new Bullet(bx, by, -75, bSpeed));  
        }

        if (frameCount % Math.max(30, 120 - level * 10) == 0) {
            spawnEnemy();
        }

        if (frameCount % 600 == 0) level++;

        // 更新子彈軌跡
        for (int i = bullets.size() - 1; i >= 0; i--) {
            Bullet b = bullets.get(i);
            b.update();
            
            // 飛出螢幕邊界時清除
            if (b.y < 0 || b.x < 0 || b.x > WIDTH) {
                bullets.remove(i);
            }
        }

        // 更新敵人與碰撞判定
        for (int i = enemies.size() - 1; i >= 0; i--) {
            Enemy e = enemies.get(i);
            e.update(player, gridMap);

            // 玩家撞到敵機
            if (e.getBounds().intersects(player.getBounds())) {
                player.takeDamage();
                enemies.remove(i); 
                continue;
            }

            // 子彈打到敵機
            for (int j = bullets.size() - 1; j >= 0; j--) {
                Bullet b = bullets.get(j);
                if (e.getBounds().intersects(b.getBounds())) {
                    score += 100;
                    bullets.remove(j);
                    enemies.remove(i);
                    break; 
                }
            }
        }
    }

    private void spawnEnemy() {
        Random rand = new Random();
        int gridX = rand.nextInt(COLS);
        if (gridMap[gridX][0] == 0) {
            enemies.add(new Enemy(gridX * TILE_SIZE, 0));
        }
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g); 
        Graphics2D g2d = (Graphics2D) g;
        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        // ==========================================
        // 繪製開始畫面 (START)
        // ==========================================
        if (currentState == GameState.START) {
            g.setColor(Color.YELLOW);
            g.setFont(new Font("Arial", Font.BOLD, 60));
            g.drawString("1945 AIR FORCE", WIDTH / 2 - 240, HEIGHT / 2 - 50);
            
            g.setColor(Color.WHITE);
            g.setFont(new Font("Arial", Font.BOLD, 24));
            // 簡單的一閃一閃特效
            if (System.currentTimeMillis() % 1000 < 500) {
                g.drawString("Press [ ENTER ] to Start", WIDTH / 2 - 130, HEIGHT / 2 + 50);
            }
            
            g.setFont(new Font("Arial", Font.PLAIN, 16));
            g.setColor(Color.LIGHT_GRAY);
            g.drawString("Controls: WASD to Move | SPACE to Shoot | P to Pause", WIDTH / 2 - 200, HEIGHT - 50);
            return; // 畫完開始畫面就結束，不畫底下的遊戲物件
        }

        // ==========================================
        // 繪製遊戲進行畫面 (PLAYING / GAME_OVER)
        // ==========================================
        g.setColor(new Color(30, 30, 30));
        for (int i = 0; i < WIDTH; i += TILE_SIZE) g.drawLine(i, 0, i, HEIGHT);
        for (int i = 0; i < HEIGHT; i += TILE_SIZE) g.drawLine(0, i, WIDTH, i);

        // 畫障礙物
        g.setColor(Color.GRAY);
        for (int x = 0; x < COLS; x++) {
            for (int y = 0; y < ROWS; y++) {
                if (gridMap[x][y] == 1) {
                    g.fillRect(x * TILE_SIZE + 2, y * TILE_SIZE + 2, TILE_SIZE - 4, TILE_SIZE - 4);
                }
            }
        }

        if (player != null) player.draw(g);
        for (Bullet b : bullets) b.draw(g);
        for (Enemy e : enemies) e.draw(g);

        // 畫 UI 資訊
        g.setColor(Color.WHITE);
        g.setFont(new Font("Arial", Font.BOLD, 18));
        g.drawString("SCORE: " + score, 10, 25);
        g.drawString("LEVEL: " + level, 150, 25);
        
        if (player != null) {
            g.setColor(Color.RED);
            g.drawString("HP: ", WIDTH - 120, 25);
            for (int i = 0; i < player.hp; i++) {
                g.fillRect(WIDTH - 85 + (i * 20), 10, 15, 15);
            }
        }

        // 畫遊戲結束畫面
        if (currentState == GameState.GAME_OVER) {
            g.setColor(new Color(0, 0, 0, 150));
            g.fillRect(0, 0, WIDTH, HEIGHT);
            g.setColor(Color.RED);
            g.setFont(new Font("Arial", Font.BOLD, 50));
            g.drawString("GAME OVER", WIDTH / 2 - 150, HEIGHT / 2);
            g.setColor(Color.WHITE);
            g.setFont(new Font("Arial", Font.PLAIN, 24));
            if (System.currentTimeMillis() % 1000 < 500) {
                g.drawString("Press [ ENTER ] to Restart", WIDTH / 2 - 140, HEIGHT / 2 + 50);
            }
        }

        // 畫暫停畫面
        if (paused && currentState == GameState.PLAYING) {
            g.setColor(Color.YELLOW);
            g.setFont(new Font("Arial", Font.BOLD, 50));
            g.drawString("PAUSED", WIDTH / 2 - 100, HEIGHT / 2);
        }
    }

    // ==========================================
    // 鍵盤控制與狀態切換
    // ==========================================
    @Override
    public void keyPressed(KeyEvent e) {
        pressedKeys.add(e.getKeyCode());
        
        if (currentState == GameState.START) {
            // 在開始畫面按下 Enter，初始化並進入遊戲
            if (e.getKeyCode() == KeyEvent.VK_ENTER) {
                initGame();
                currentState = GameState.PLAYING;
            }
        } 
        else if (currentState == GameState.PLAYING) {
            // 在遊玩時按下 P，暫停遊戲
            if (e.getKeyCode() == KeyEvent.VK_P) {
                paused = !paused;
            }
        } 
        else if (currentState == GameState.GAME_OVER) {
            // 在結束畫面按下 Enter 或是 R，重新初始化並進入遊戲
            if (e.getKeyCode() == KeyEvent.VK_ENTER || e.getKeyCode() == KeyEvent.VK_R) {
                initGame();
                currentState = GameState.PLAYING;
            }
        }
    }
    
    @Override
    public void keyReleased(KeyEvent e) { pressedKeys.remove(e.getKeyCode()); }
    @Override
    public void keyTyped(KeyEvent e) {}
}

// ==========================================
// Base Entity Class
// ==========================================
abstract class Entity {
    int x, y, width, height, speed;
    public Rectangle getBounds() { return new Rectangle(x, y, width, height); }
    public abstract void draw(Graphics g);
}

// ==========================================
// Player Class
// ==========================================
class Player extends Entity {
    int hp = 3;
    int invincibleTimer = 0; 
    
    public Player(int startX, int startY) {
        this.x = startX;
        this.y = startY;
        this.width = 30;
        this.height = 30;
        this.speed = 5; 
    }

    public void update(Set<Integer> keys, int[][] gridMap) {
        if (invincibleTimer > 0) invincibleTimer--; 

        int dx = 0, dy = 0;
        if (keys.contains(KeyEvent.VK_W) || keys.contains(KeyEvent.VK_UP)) dy = -speed;
        if (keys.contains(KeyEvent.VK_S) || keys.contains(KeyEvent.VK_DOWN)) dy = speed;
        if (keys.contains(KeyEvent.VK_A) || keys.contains(KeyEvent.VK_LEFT)) dx = -speed;
        if (keys.contains(KeyEvent.VK_D) || keys.contains(KeyEvent.VK_RIGHT)) dx = speed;

        int nextX = Math.max(0, Math.min(x + dx, GamePanel.WIDTH - width));
        int nextY = Math.max(0, Math.min(y + dy, GamePanel.HEIGHT - height));
        
        int gridX = (nextX + width/2) / GamePanel.TILE_SIZE;
        int gridY = (nextY + height/2) / GamePanel.TILE_SIZE;
        
        if (gridX >= 0 && gridX < GamePanel.COLS && gridY >= 0 && gridY < GamePanel.ROWS) {
            if (gridMap[gridX][gridY] == 1) {
                takeDamage();
                gridMap[gridX][gridY] = 0; 
            } else {
                x = nextX;
                y = nextY;
            }
        }
    }

    public void takeDamage() { 
        if (invincibleTimer == 0) {
            hp--; 
            invincibleTimer = 60; 
        }
    }
    
    public boolean isAlive() { return hp > 0; }

    @Override
    public void draw(Graphics g) {
        if (invincibleTimer > 0 && (invincibleTimer % 10 < 5)) {
            return; 
        }
        
        g.setColor(Color.CYAN);
        int[] xPoints = {x + width / 2, x, x + width};
        int[] yPoints = {y, y + height, y + height};
        g.fillPolygon(xPoints, yPoints, 3);
    }
}

// ==========================================
// Enemy Class with BFS Pathfinding
// ==========================================
class Enemy extends Entity {
    private int targetGridX = -1;
    private int targetGridY = -1;

    public Enemy(int startX, int startY) {
        this.x = startX;
        this.y = startY;
        this.width = GamePanel.TILE_SIZE;
        this.height = GamePanel.TILE_SIZE;
        this.speed = 2;
    }

    public void update(Player player, int[][] gridMap) {
        if (targetGridX == -1 || isAtTargetGrid()) {
            Point nextStep = getNextBFSNode(player, gridMap);
            if (nextStep != null) {
                targetGridX = nextStep.x;
                targetGridY = nextStep.y;
            } else {
                y += speed;
                return;
            }
        }

        int targetPixelX = targetGridX * GamePanel.TILE_SIZE;
        int targetPixelY = targetGridY * GamePanel.TILE_SIZE;

        if (x < targetPixelX) x += Math.min(speed, targetPixelX - x);
        else if (x > targetPixelX) x -= Math.min(speed, x - targetPixelX);

        if (y < targetPixelY) y += Math.min(speed, targetPixelY - y);
        else if (y > targetPixelY) y -= Math.min(speed, y - targetPixelY);
    }

    private boolean isAtTargetGrid() {
        return targetGridX != -1 && x == targetGridX * GamePanel.TILE_SIZE && y == targetGridY * GamePanel.TILE_SIZE;
    }

    private Point getNextBFSNode(Player player, int[][] gridMap) {
        int startX = x / GamePanel.TILE_SIZE;
        int startY = y / GamePanel.TILE_SIZE;
        int goalX = (player.x + player.width/2) / GamePanel.TILE_SIZE;
        int goalY = (player.y + player.height/2) / GamePanel.TILE_SIZE;

        if (startX == goalX && startY == goalY) return new Point(goalX, goalY);

        boolean[][] visited = new boolean[GamePanel.COLS][GamePanel.ROWS];
        Point[][] parentMap = new Point[GamePanel.COLS][GamePanel.ROWS];
        Queue<Point> queue = new LinkedList<>();

        Point start = new Point(startX, startY);
        queue.add(start);
        visited[startX][startY] = true;

        int[] dx = {0, 0, -1, 1}; 
        int[] dy = {-1, 1, 0, 0};

        boolean found = false;

        while (!queue.isEmpty()) {
            Point current = queue.poll();

            if (current.x == goalX && current.y == goalY) {
                found = true;
                break;
            }

            for (int i = 0; i < 4; i++) {
                int nx = current.x + dx[i];
                int ny = current.y + dy[i];

                if (nx >= 0 && nx < GamePanel.COLS && ny >= 0 && ny < GamePanel.ROWS) {
                    if (!visited[nx][ny] && gridMap[nx][ny] == 0) {
                        visited[nx][ny] = true;
                        parentMap[nx][ny] = current;
                        queue.add(new Point(nx, ny));
                    }
                }
            }
        }

        if (found) {
            Point step = new Point(goalX, goalY);
            while (parentMap[step.x][step.y] != null && !parentMap[step.x][step.y].equals(start)) {
                step = parentMap[step.x][step.y];
            }
            return step;
        }
        return null; 
    }

    @Override
    public void draw(Graphics g) {
        g.setColor(Color.RED);
        int[] xPoints = {x, x + width, x + width / 2};
        int[] yPoints = {y, y, y + height};
        g.fillPolygon(xPoints, yPoints, 3);
    }
}

// ==========================================
// Bullet Class
// ==========================================
class Bullet extends Entity {
    double exactX, exactY; 
    double dx, dy;

    public Bullet(int startX, int startY, double angle, int speed) {
        this.exactX = startX;
        this.exactY = startY;
        this.x = startX;
        this.y = startY;
        this.width = 6;
        this.height = 12;
        this.speed = speed;
        
        this.dx = Math.cos(Math.toRadians(angle)) * speed;
        this.dy = Math.sin(Math.toRadians(angle)) * speed;
    }
    
    public void update() { 
        exactX += dx;
        exactY += dy;
        x = (int) exactX; 
        y = (int) exactY;
    }
    
    @Override
    public void draw(Graphics g) {
        g.setColor(Color.YELLOW);
        g.fillOval(x, y, width, height); 
    }
}