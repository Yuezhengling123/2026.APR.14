package game;

import bagel.AbstractGame;
import bagel.DrawOptions;
import bagel.Font;
import bagel.Image;
import bagel.Input;
import bagel.Keys;
import bagel.Window;
import bagel.util.Point;
import bagel.util.Rectangle;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Properties;

public class ShadowAliens extends AbstractGame {
    private static final int WAVE_NUMBER = 1;

    private final Properties gameProps;
    private final int screenWidth;
    private final int screenHeight;

    private final Image playerImage;
    private final Image playerLifeImage;
    private final Image enemyImage;
    private final Image projectileImage;
    private final Image explosionImage;

    private final Font defaultFont;
    private final Font pausedTitleFont;
    private final DrawOptions textOptions;

    private final double playerY;
    private final double playerSpeed;
    private final int playerShootCooldown;
    private final int initialLives;

    private final double lifeStartX;
    private final double lifeStartY;
    private final double lifeGap;
    private final double waveX;
    private final double waveY;
    private final double scoreX;
    private final double scoreY;
    private final double pausedTitleY;
    private final double controlsStartY;
    private final double controlsRowGap;
    private final double timescaleX;
    private final double timescaleY;

    private final String waveText;
    private final String scoreText;
    private final String pausedTitleText;
    private final String[] controlsText;
    private final String timescaleText;

    private final double projectileSpeed;
    private final int explosionDuration;

    private final List<Enemy> enemies = new ArrayList<>();
    private final List<Projectile> projectiles = new ArrayList<>();
    private final List<Explosion> explosions = new ArrayList<>();

    private ScreenState screenState;
    private double playerX;
    private int lives;
    private int score;
    private int frameCount;
    private int cooldownRemaining;
    private int timescale;
    private int slowFrameCounter;
    private boolean invincible;
    private boolean shootQueued;

    public ShadowAliens(Properties gameProps) {
        super(Integer.parseInt(gameProps.getProperty("window.width")),
                Integer.parseInt(gameProps.getProperty("window.height")),
                "Shadow Aliens");

        this.gameProps = gameProps;
        this.screenWidth = Integer.parseInt(gameProps.getProperty("window.width"));
        this.screenHeight = Integer.parseInt(gameProps.getProperty("window.height"));

        playerImage = new Image(gameProps.getProperty("player.image"));
        playerLifeImage = new Image(gameProps.getProperty("playerLives.image"));
        enemyImage = new Image(gameProps.getProperty("enemy.image"));
        projectileImage = new Image(gameProps.getProperty("projectile.image"));
        explosionImage = new Image(gameProps.getProperty("explosion.image"));

        defaultFont = new Font(gameProps.getProperty("text.font"),
                Integer.parseInt(gameProps.getProperty("text.size")));
        pausedTitleFont = new Font(gameProps.getProperty("text.font"),
                (int) Math.round(Double.parseDouble(gameProps.getProperty("pausedTitle.size"))));
        textOptions = colourOptions(gameProps.getProperty("text.colour"));

        double[] backgroundColour = parsePairOrTriple(gameProps.getProperty("background.colour"));
        Window.setClearColour(backgroundColour[0], backgroundColour[1], backgroundColour[2]);

        playerY = Double.parseDouble(gameProps.getProperty("player.posY"));
        playerSpeed = Double.parseDouble(gameProps.getProperty("player.speed"));
        playerShootCooldown = Integer.parseInt(gameProps.getProperty("player.shootCooldown"));
        initialLives = Integer.parseInt(gameProps.getProperty("player.initialLives"));

        double[] lifeStart = parsePairOrTriple(gameProps.getProperty("playerLives.startPosition"));
        lifeStartX = lifeStart[0];
        lifeStartY = lifeStart[1];
        lifeGap = Double.parseDouble(gameProps.getProperty("playerLives.gap"));

        double[] wavePos = parsePairOrTriple(gameProps.getProperty("wave.pos"));
        waveX = wavePos[0];
        waveY = wavePos[1];
        waveText = gameProps.getProperty("wave.text");

        double[] scorePos = parsePairOrTriple(gameProps.getProperty("score.pos"));
        scoreX = scorePos[0];
        scoreY = scorePos[1];
        scoreText = gameProps.getProperty("score.text");

        pausedTitleText = gameProps.getProperty("pausedTitle.text");
        pausedTitleY = Double.parseDouble(gameProps.getProperty("pausedTitle.posY"));
        controlsText = gameProps.getProperty("controlsList.text").split(",");
        controlsStartY = Double.parseDouble(gameProps.getProperty("controlsList.startPosY"));
        controlsRowGap = Double.parseDouble(gameProps.getProperty("controlsList.rowGap"));

        timescaleText = gameProps.getProperty("timescale.text");
        double[] timescalePos = parsePairOrTriple(gameProps.getProperty("timescale.pos"));
        timescaleX = timescalePos[0];
        timescaleY = timescalePos[1];

        projectileSpeed = Double.parseDouble(gameProps.getProperty("projectile.movementSpeed"));
        explosionDuration = Integer.parseInt(gameProps.getProperty("explosion.duration"));

        resetGame();
    }

    @Override
    protected void update(Input input) {
        handleGlobalInput(input);

        if (screenState == ScreenState.BATTLE && input.wasPressed(Keys.SPACE) && cooldownRemaining <= 0) {
            shootQueued = true;
        }

        if (screenState == ScreenState.BATTLE && shouldRunSimulationFrame()) {
            simulateBattleFrame(input);
        }

        drawBattleScreen();

        if (screenState == ScreenState.PAUSE) {
            drawPauseOverlay();
        }
    }

    private void handleGlobalInput(Input input) {
        if (input.wasPressed(Keys.ESCAPE)) {
            screenState = screenState == ScreenState.BATTLE ? ScreenState.PAUSE : ScreenState.BATTLE;
        }
        if (input.wasPressed(Keys.G)) {
            increaseTimescale();
        }
        if (input.wasPressed(Keys.F)) {
            decreaseTimescale();
        }
        if (input.wasPressed(Keys.I)) {
            invincible = !invincible;
        }
        if (input.wasPressed(Keys.R)) {
            resetGame();
        }
    }

    private boolean shouldRunSimulationFrame() {
        if (timescale > 0) {
            return true;
        }

        slowFrameCounter++;
        if (slowFrameCounter >= Math.abs(timescale)) {
            slowFrameCounter = 0;
            return true;
        }
        return false;
    }

    private void simulateBattleFrame(Input input) {
        int steps = timescale > 0 ? timescale : 1;
        for (int i = 0; i < steps; i++) {
            updatePlayer(input);
            updateShooting(i == 0);
            updateEnemies();
            updateProjectiles();
            updateExplosions();
            handleCollisions();
            frameCount++;
        }
    }

    private void updatePlayer(Input input) {
        boolean movingLeft = input.isDown(Keys.A);
        boolean movingRight = input.isDown(Keys.D);

        if (movingLeft == movingRight) {
            return;
        }

        if (movingLeft) {
            playerX -= playerSpeed;
        } else {
            playerX += playerSpeed;
        }

        double halfWidth = playerImage.getWidth() / 2.0;
        playerX = Math.max(halfWidth, Math.min(screenWidth - halfWidth, playerX));
    }

    private void updateShooting(boolean canReadPress) {
        if (cooldownRemaining > 0) {
            cooldownRemaining--;
        }

        if (canReadPress && shootQueued) {
            projectiles.add(new Projectile(playerX, playerY));
            cooldownRemaining = playerShootCooldown;
            shootQueued = false;
        }
    }

    private void updateEnemies() {
        for (Enemy enemy : enemies) {
            if (!enemy.active && !enemy.destroyed && frameCount >= enemy.arrivalTime) {
                enemy.active = true;
                enemy.y = -enemyImage.getHeight() / 2.0;
            }

            if (enemy.active) {
                enemy.y += enemy.speed;
                if (enemy.y - enemyImage.getHeight() / 2.0 > screenHeight) {
                    enemy.destroyed = true;
                    enemy.active = false;
                }
            }
        }
    }

    private void updateProjectiles() {
        for (Projectile projectile : projectiles) {
            projectile.y -= projectileSpeed;
            if (projectile.y + projectileImage.getHeight() / 2.0 < 0) {
                projectile.destroyed = true;
            }
        }
        projectiles.removeIf(projectile -> projectile.destroyed);
    }

    private void updateExplosions() {
        for (Explosion explosion : explosions) {
            explosion.framesRemaining--;
        }
        explosions.removeIf(explosion -> explosion.framesRemaining <= 0);
    }

    private void handleCollisions() {
        Rectangle playerBox = playerImage.getBoundingBoxAt(new Point(playerX, playerY));

        for (Enemy enemy : enemies) {
            if (!enemy.active || enemy.destroyed) {
                continue;
            }

            Rectangle enemyBox = enemyImage.getBoundingBoxAt(new Point(enemy.x, enemy.y));
            if (enemyBox.intersects(playerBox)) {
                enemy.destroyed = true;
                enemy.active = false;
                if (!invincible) {
                    lives--;
                    if (lives <= 0) {
                        Window.close();
                    }
                }
                continue;
            }

            for (Projectile projectile : projectiles) {
                if (projectile.destroyed) {
                    continue;
                }

                Rectangle projectileBox = projectileImage.getBoundingBoxAt(new Point(projectile.x, projectile.y));
                if (enemyBox.intersects(projectileBox)) {
                    enemy.destroyed = true;
                    enemy.active = false;
                    projectile.destroyed = true;
                    score++;
                    explosions.add(new Explosion(enemy.x, enemy.y, explosionDuration));
                    break;
                }
            }
        }

        projectiles.removeIf(projectile -> projectile.destroyed);
    }

    private void drawBattleScreen() {
        for (Explosion explosion : explosions) {
            explosionImage.draw(explosion.x, explosion.y);
        }

        for (Enemy enemy : enemies) {
            if (enemy.active && !enemy.destroyed) {
                enemyImage.draw(enemy.x, enemy.y);
            }
        }

        playerImage.draw(playerX, playerY);

        for (Projectile projectile : projectiles) {
            projectileImage.draw(projectile.x, projectile.y);
        }

        drawInformation();
    }

    private void drawInformation() {
        for (int i = 0; i < lives; i++) {
            playerLifeImage.draw(lifeStartX + i * lifeGap, lifeStartY);
        }
        defaultFont.drawString(waveText + " " + WAVE_NUMBER, waveX, waveY, textOptions);
        defaultFont.drawString(scoreText + " " + score, scoreX, scoreY, textOptions);
    }

    private void drawPauseOverlay() {
        drawCentered(pausedTitleFont, pausedTitleText, pausedTitleY);

        for (int i = 0; i < controlsText.length; i++) {
            drawCentered(defaultFont, controlsText[i], controlsStartY + i * controlsRowGap);
        }

        defaultFont.drawString(timescaleText + " " + timescaleLabel(), timescaleX, timescaleY, textOptions);
    }

    private void drawCentered(Font font, String text, double y) {
        font.drawString(text, (screenWidth - font.getWidth(text)) / 2.0, y, textOptions);
    }

    private String timescaleLabel() {
        if (timescale > 0) {
            return Integer.toString(timescale);
        }
        return "1/" + Math.abs(timescale);
    }

    private void resetGame() {
        screenState = ScreenState.BATTLE;
        playerX = screenWidth / 2.0;
        lives = initialLives;
        score = 0;
        frameCount = 0;
        cooldownRemaining = 0;
        timescale = 1;
        slowFrameCounter = 0;
        invincible = false;
        shootQueued = false;
        projectiles.clear();
        explosions.clear();
        loadEnemies();
    }

    private void loadEnemies() {
        enemies.clear();
        gameProps.stringPropertyNames().stream()
                .filter(key -> key.matches("enemy\\.\\d+\\.arrivalTime"))
                .map(key -> Integer.parseInt(key.split("\\.")[1]))
                .sorted(Comparator.naturalOrder())
                .forEach(index -> enemies.add(new Enemy(
                        Double.parseDouble(gameProps.getProperty("enemy." + index + ".posX")),
                        Integer.parseInt(gameProps.getProperty("enemy." + index + ".arrivalTime")),
                        Double.parseDouble(gameProps.getProperty("enemy." + index + ".movementSpeed")))));
    }

    private void increaseTimescale() {
        if (timescale < -2) {
            timescale++;
        } else if (timescale == -2) {
            timescale = 1;
        } else {
            timescale++;
        }
        slowFrameCounter = 0;
    }

    private void decreaseTimescale() {
        if (timescale > 1) {
            timescale--;
        } else if (timescale == 1) {
            timescale = -2;
        } else {
            timescale--;
        }
        slowFrameCounter = 0;
    }

    private static DrawOptions colourOptions(String value) {
        double[] colour = parsePairOrTriple(value);
        return new DrawOptions().setBlendColour(colour[0], colour[1], colour[2]);
    }

    private static double[] parsePairOrTriple(String value) {
        String[] pieces = value.split(",");
        double[] numbers = new double[Math.max(3, pieces.length)];
        for (int i = 0; i < pieces.length; i++) {
            numbers[i] = Double.parseDouble(pieces[i].trim());
        }
        return numbers;
    }

    public static void main(String[] args) {
        String dataPath = System.getProperty("gameData", "gameData.properties");
        Properties gameProps = IOUtils.readPropertiesFile(dataPath);
        ShadowAliens game = new ShadowAliens(gameProps);
        game.run();
    }

    private enum ScreenState {
        BATTLE,
        PAUSE
    }

    private static class Enemy {
        private final double x;
        private final int arrivalTime;
        private final double speed;
        private double y;
        private boolean active;
        private boolean destroyed;

        private Enemy(double x, int arrivalTime, double speed) {
            this.x = x;
            this.arrivalTime = arrivalTime;
            this.speed = speed;
        }
    }

    private static class Projectile {
        private final double x;
        private double y;
        private boolean destroyed;

        private Projectile(double x, double y) {
            this.x = x;
            this.y = y;
        }
    }

    private static class Explosion {
        private final double x;
        private final double y;
        private int framesRemaining;

        private Explosion(double x, double y, int framesRemaining) {
            this.x = x;
            this.y = y;
            this.framesRemaining = framesRemaining;
        }
    }
}
