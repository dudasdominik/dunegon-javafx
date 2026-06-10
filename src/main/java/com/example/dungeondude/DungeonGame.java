package com.example.dungeondude;

import javafx.animation.PauseTransition;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class DungeonGame extends Application {

    private static final int TILE_SIZE = 32;
    private static final int HUD_HEIGHT = 50;

    private char[][] map;
    private int rows;
    private int cols;

    private Canvas canvas;

    private int playerX;
    private int playerY;

    private int playerHp = 100;
    private int playerMaxHp = 100;
    private int playerDamage = 20;
    private int keys = 0;
    private int doorsRemaining = 0;
    private int gold = 0;

    private int facingDx = 0;
    private int facingDy = 1;

    private long lastPlayerAttackTime = 0;
    private static final long PLAYER_ATTACK_COOLDOWN = 400;
    private static final int SKELETON_CHASE_DISTANCE = 6;
    private static final int TRAP_DAMAGE = 20;

    private final List<Skeleton> skeletons = new ArrayList<>();
    private final Random random = new Random();

    private boolean gameOver = false;
    private boolean gameWon = false;

    @Override
    public void start(Stage stage) throws Exception {
        loadMap("map.txt");

        canvas = new Canvas(cols * TILE_SIZE, rows * TILE_SIZE + HUD_HEIGHT);

        Scene scene = new Scene(new StackPane(canvas));

        scene.setOnKeyPressed(event -> {
            if (gameOver || gameWon) {
                return;
            }

            KeyCode key = event.getCode();

            if (key == KeyCode.W || key == KeyCode.UP) {
                facingDx = 0;
                facingDy = -1;
                movePlayer(0, -1);
            } else if (key == KeyCode.S || key == KeyCode.DOWN) {
                facingDx = 0;
                facingDy = 1;
                movePlayer(0, 1);
            } else if (key == KeyCode.A || key == KeyCode.LEFT) {
                facingDx = -1;
                facingDy = 0;
                movePlayer(-1, 0);
            } else if (key == KeyCode.D || key == KeyCode.RIGHT) {
                facingDx = 1;
                facingDy = 0;
                movePlayer(1, 0);
            } else if (key == KeyCode.SPACE) {
                playerAttack();
            }

            draw();
        });

        draw();

        stage.setTitle("Dungeon Game");
        stage.setScene(scene);
        stage.show();

        startSkeletonMovement();
    }

    private void loadMap(String fileName) throws IOException {
        InputStream inputStream = getClass().getResourceAsStream("/" + fileName);

        if (inputStream == null) {
            throw new IOException("Nem találom ezt a fájlt: " + fileName);
        }

        List<String> lines = new BufferedReader(new InputStreamReader(inputStream))
                .lines()
                .map(line -> line.replace("\uFEFF", "").stripTrailing())
                .toList();

        if (lines.isEmpty()) {
            throw new IOException("A map.txt üres!");
        }

        rows = lines.size();
        cols = lines.get(0).length();

        System.out.println("Map ellenőrzés:");
        System.out.println("Sorok száma: " + rows);
        System.out.println("Oszlopok száma: " + cols);

        for (int i = 0; i < lines.size(); i++) {
            System.out.println((i + 1) + ". sor hossza: " + lines.get(i).length() + " | " + lines.get(i));

            if (lines.get(i).length() != cols) {
                throw new IOException(
                        "Hibás map.txt! A(z) " + (i + 1) + ". sor hossza "
                                + lines.get(i).length()
                                + ", de az első sor hossza "
                                + cols
                );
            }
        }

        map = new char[rows][cols];
        skeletons.clear();
        doorsRemaining = 0;

        for (int y = 0; y < rows; y++) {
            String line = lines.get(y);

            for (int x = 0; x < cols; x++) {
                char c = line.charAt(x);

                if (c == 'P') {
                    playerX = x;
                    playerY = y;
                    map[y][x] = 'X';
                } else if (c == 'S') {
                    skeletons.add(new Skeleton(x, y));
                    map[y][x] = 'X';
                } else if (c == 'X' || c == '-' || c == 'H' || c == 'K' || c == 'D' || c == 'E' || c == 'C' || c == 'T') {
                    map[y][x] = c;
                    if (c == 'D') {
                        doorsRemaining++;
                    }
                } else {
                    throw new IOException(
                            "Ismeretlen karakter a map.txt-ben: '" + c + "' "
                                    + "a(z) " + (y + 1) + ". sorban, "
                                    + (x + 1) + ". oszlopban."
                    );
                }
            }
        }
    }

    private void movePlayer(int dx, int dy) {
        int newX = playerX + dx;
        int newY = playerY + dy;

        if (!isPlayerWalkable(newX, newY)) {
            return;
        }

        Skeleton skeleton = getSkeletonAt(newX, newY);

        if (skeleton != null) {
            return;
        }

        playerX = newX;
        playerY = newY;

        handlePlayerTile();
    }

    private void handlePlayerTile() {
        char tile = map[playerY][playerX];

        if (tile == 'H') {
            int healAmount = 30;

            playerHp += healAmount;

            if (playerHp > playerMaxHp) {
                playerHp = playerMaxHp;
            }

            map[playerY][playerX] = 'X';

            System.out.println("Felvettél egy heal itemet! HP: " + playerHp + "/" + playerMaxHp);

        } else if (tile == 'K') {
            keys++;
            map[playerY][playerX] = 'X';

            System.out.println("Felvettél egy kulcsot! Kulcsok: " + keys);

        } else if (tile == 'D') {
            keys--;
            doorsRemaining--;

            map[playerY][playerX] = 'X';

            System.out.println("Kinyitottál egy ajtót! Maradék kulcsok: " + keys);
            System.out.println("Hátralévő ajtók: " + doorsRemaining);

        } else if (tile == 'G') {
            int goldAmount = 10;

            gold += goldAmount;
            map[playerY][playerX] = 'X';

            System.out.println("Felvettél " + goldAmount + " goldot! Összes gold: " + gold);

        } else if (tile == 'C') {
            openChest();
            map[playerY][playerX] = 'X';
        }else if (tile == 'T') {
            playerHp -= TRAP_DAMAGE;

            if (playerHp < 0) {
                playerHp = 0;
            }

            map[playerY][playerX] = 'X';

            System.out.println("Csapdára léptél! -" + TRAP_DAMAGE + " HP. Jelenlegi HP: " + playerHp);

            if (playerHp <= 0) {
                gameOver = true;
                System.out.println("GAME OVER");
            }
        }
        else if (tile == 'E') {
            if (doorsRemaining == 0) {
                gameWon = true;
                System.out.println("YOU WIN!");
            } else {
                System.out.println("Még nem mehetsz ki! Hátralévő ajtók: " + doorsRemaining);
            }
        }
    }


    private void openChest() {
        int reward = random.nextInt(4);

        if (reward == 0) {
            int goldAmount = 20;
            gold += goldAmount;

            System.out.println("Ládából kaptál " + goldAmount + " goldot! Összes gold: " + gold);

        } else if (reward == 1) {
            int healAmount = 30;

            playerHp += healAmount;

            if (playerHp > playerMaxHp) {
                playerHp = playerMaxHp;
            }

            System.out.println("Ládából kaptál heal-t! HP: " + playerHp + "/" + playerMaxHp);

        } else if (reward == 2) {
            int damageBoost = 10;
            playerDamage += damageBoost;

            System.out.println("Ládából kaptál damage boostot! Damage: " + playerDamage);

        } else if (reward == 3) {
            keys++;

            System.out.println("Ládából kaptál egy kulcsot! Kulcsok: " + keys);
        }
    }

    private void playerAttack() {
        long now = System.currentTimeMillis();

        if (now - lastPlayerAttackTime < PLAYER_ATTACK_COOLDOWN) {
            return;
        }

        lastPlayerAttackTime = now;

        int attackX = playerX + facingDx;
        int attackY = playerY + facingDy;

        Skeleton skeleton = getSkeletonAt(attackX, attackY);

        if (skeleton != null) {
            skeleton.hp -= playerDamage;

            System.out.println("Megütötted a skeleton-t! Maradék HP: " + skeleton.hp);

            if (skeleton.hp <= 0) {
                skeletons.remove(skeleton);
                System.out.println("Skeleton meghalt!");
            }
        }
    }

    private void startSkeletonMovement() {
        PauseTransition delay = new PauseTransition(Duration.millis(600));

        delay.setOnFinished(event -> {
            if (!gameOver && !gameWon) {
                updateSkeletons();
                draw();
                delay.playFromStart();
            }
        });

        delay.play();
    }

    private void updateSkeletons() {
        for (Skeleton skeleton : skeletons) {
            if (isNextToPlayer(skeleton)) {
                skeletonAttack(skeleton);
            } else if (isPlayerCloseToSkeleton(skeleton)) {
                moveSkeletonTowardsPlayer(skeleton);
            } else {
                moveSkeletonRandomly(skeleton);
            }
        }
    }

    private void skeletonAttack(Skeleton skeleton) {
        long now = System.currentTimeMillis();

        if (now - skeleton.lastAttackTime < skeleton.attackCooldown) {
            return;
        }

        skeleton.lastAttackTime = now;

        playerHp -= skeleton.damage;

        System.out.println("Skeleton megütött! Player HP: " + playerHp);

        if (playerHp <= 0) {
            playerHp = 0;
            gameOver = true;
            System.out.println("GAME OVER");
        }
    }

    private void moveSkeletonRandomly(Skeleton skeleton) {
        int[][] directions = {
                {0, -1},
                {0, 1},
                {-1, 0},
                {1, 0}
        };

        int[] dir = directions[random.nextInt(directions.length)];

        int newX = skeleton.x + dir[0];
        int newY = skeleton.y + dir[1];

        if (!isSkeletonWalkable(newX, newY)) {
            return;
        }

        if (getSkeletonAt(newX, newY) != null) {
            return;
        }

        if (newX == playerX && newY == playerY) {
            return;
        }

        skeleton.x = newX;
        skeleton.y = newY;
    }

    private boolean isPlayerWalkable(int x, int y) {
        if (x < 0 || y < 0 || y >= rows || x >= cols) {
            return false;
        }

        char tile = map[y][x];

        if (tile == '-') {
            return false;
        }

        if (tile == 'D') {
            return keys > 0;
        }

        if (tile == 'E') {
            return doorsRemaining == 0;
        }

        return tile == 'X'
                || tile == 'H'
                || tile == 'K'
                || tile == 'G'
                || tile == 'C'
                || tile == 'T';
    }

    private boolean isSkeletonWalkable(int x, int y) {
        if (x < 0 || y < 0 || y >= rows || x >= cols) {
            return false;
        }

        return map[y][x] == 'X';
    }

    private Skeleton getSkeletonAt(int x, int y) {
        for (Skeleton skeleton : skeletons) {
            if (skeleton.x == x && skeleton.y == y) {
                return skeleton;
            }
        }

        return null;
    }

    private boolean isNextToPlayer(Skeleton skeleton) {
        int distanceX = Math.abs(skeleton.x - playerX);
        int distanceY = Math.abs(skeleton.y - playerY);

        return distanceX + distanceY == 1;
    }

    private boolean isPlayerCloseToSkeleton(Skeleton skeleton) {
        int distanceX = Math.abs(skeleton.x - playerX);
        int distanceY = Math.abs(skeleton.y - playerY);

        return distanceX + distanceY <= SKELETON_CHASE_DISTANCE;
    }

    private void moveSkeletonTowardsPlayer(Skeleton skeleton) {
        int bestX = skeleton.x;
        int bestY = skeleton.y;
        int bestDistance = Math.abs(skeleton.x - playerX) + Math.abs(skeleton.y - playerY);

        int[][] directions = {
                {0, -1},
                {0, 1},
                {-1, 0},
                {1, 0}
        };

        for (int[] dir : directions) {
            int newX = skeleton.x + dir[0];
            int newY = skeleton.y + dir[1];

            if (!isSkeletonWalkable(newX, newY)) {
                continue;
            }

            if (getSkeletonAt(newX, newY) != null) {
                continue;
            }

            if (newX == playerX && newY == playerY) {
                continue;
            }

            int newDistance = Math.abs(newX - playerX) + Math.abs(newY - playerY);

            if (newDistance < bestDistance) {
                bestDistance = newDistance;
                bestX = newX;
                bestY = newY;
            }
        }

        if (bestX == skeleton.x && bestY == skeleton.y) {
            moveSkeletonRandomly(skeleton);
        } else {
            skeleton.x = bestX;
            skeleton.y = bestY;
        }
    }

    private void draw() {
        GraphicsContext gc = canvas.getGraphicsContext2D();

        gc.setFill(Color.BLACK);
        gc.fillRect(0, 0, canvas.getWidth(), canvas.getHeight());

        drawHud(gc);
        drawMap(gc);
        drawSkeletons(gc);
        drawPlayer(gc);

        if (gameOver) {
            gc.setFill(Color.RED);
            gc.fillText("GAME OVER", 20, HUD_HEIGHT + 30);
        }

        if (gameWon) {
            gc.setFill(Color.LIMEGREEN);
            gc.fillText("YOU WIN!", 20, HUD_HEIGHT + 30);
        }
    }

    private void drawHud(GraphicsContext gc) {
        gc.setFill(Color.rgb(25, 25, 25));
        gc.fillRect(0, 0, canvas.getWidth(), HUD_HEIGHT);

        gc.setFill(Color.WHITE);
        gc.fillText("HP: " + playerHp + "/" + playerMaxHp, 20, 30);
        gc.fillText("DMG: " + playerDamage, 140, 30);
        gc.fillText("Skeletons: " + skeletons.size(), 230, 30);
        gc.fillText("Keys: " + keys, 360, 30);
        gc.fillText("Doors: " + doorsRemaining, 430, 30);
        gc.fillText("Gold: " + gold, 520, 30);

        int hpBarX = 20;
        int hpBarY = 36;
        int hpBarWidth = 100;
        int hpBarHeight = 8;

        gc.setFill(Color.DARKRED);
        gc.fillRect(hpBarX, hpBarY, hpBarWidth, hpBarHeight);

        double hpPercent = (double) playerHp / playerMaxHp;

        gc.setFill(Color.LIMEGREEN);
        gc.fillRect(hpBarX, hpBarY, hpBarWidth * hpPercent, hpBarHeight);
    }

    private void drawMap(GraphicsContext gc) {
        for (int y = 0; y < rows; y++) {
            for (int x = 0; x < cols; x++) {
                char tile = map[y][x];

                int drawX = x * TILE_SIZE;
                int drawY = y * TILE_SIZE + HUD_HEIGHT;

                if (tile == '-') {
                    gc.setFill(Color.LIGHTGRAY);
                } else if (tile == 'D') {
                    gc.setFill(Color.SADDLEBROWN);
                } else if (tile == 'E') {
                    gc.setFill(Color.DARKGREEN);
                } else {
                    gc.setFill(Color.rgb(55, 35, 50));
                }

                gc.fillRect(drawX, drawY, TILE_SIZE, TILE_SIZE);

                gc.setStroke(Color.rgb(30, 20, 30));
                gc.strokeRect(drawX, drawY, TILE_SIZE, TILE_SIZE);

                if (tile == 'H') {
                    gc.setFill(Color.LIMEGREEN);
                    gc.fillOval(drawX + 8, drawY + 8, TILE_SIZE - 16, TILE_SIZE - 16);

                    gc.setFill(Color.WHITE);
                    gc.fillText("+", drawX + 13, drawY + 21);

                } else if (tile == 'K') {
                    gc.setFill(Color.GOLD);
                    gc.fillOval(drawX + 9, drawY + 9, 10, 10);
                    gc.fillRect(drawX + 17, drawY + 13, 8, 4);
                    gc.fillRect(drawX + 22, drawY + 17, 4, 4);

                } else if (tile == 'D') {
                    gc.setFill(Color.BLACK);
                    gc.fillRect(drawX + 8, drawY + 6, TILE_SIZE - 16, TILE_SIZE - 12);

                    gc.setFill(Color.GOLD);
                    gc.fillOval(drawX + 21, drawY + 16, 4, 4);

                } else if (tile == 'E') {
                    gc.setFill(Color.WHITE);
                    gc.fillText("E", drawX + 12, drawY + 21);

                } else if (tile == 'G') {
                    gc.setFill(Color.GOLD);
                    gc.fillOval(drawX + 9, drawY + 9, TILE_SIZE - 18, TILE_SIZE - 18);

                    gc.setFill(Color.WHITE);
                    gc.fillText("$", drawX + 12, drawY + 21);

                } else if (tile == 'C') {
                    gc.setFill(Color.SADDLEBROWN);
                    gc.fillRect(drawX + 6, drawY + 12, TILE_SIZE - 12, TILE_SIZE - 12);

                    gc.setStroke(Color.GOLD);
                    gc.strokeRect(drawX + 6, drawY + 12, TILE_SIZE - 12, TILE_SIZE - 12);

                    gc.setFill(Color.GOLD);
                    gc.fillRect(drawX + 14, drawY + 16, 4, 6);
                }else if (tile == 'T') {
                    gc.setFill(Color.DARKRED);

                    gc.fillPolygon(
                            new double[]{drawX + 6, drawX + 12, drawX + 18},
                            new double[]{drawY + 24, drawY + 10, drawY + 24},
                            3
                    );

                    gc.fillPolygon(
                            new double[]{drawX + 14, drawX + 20, drawX + 26},
                            new double[]{drawY + 24, drawY + 10, drawY + 24},
                            3
                    );
                }
            }
        }
    }

    private void drawSkeletons(GraphicsContext gc) {
        for (Skeleton skeleton : skeletons) {
            int drawX = skeleton.x * TILE_SIZE;
            int drawY = skeleton.y * TILE_SIZE + HUD_HEIGHT;

            gc.setFill(Color.WHITE);
            gc.fillOval(
                    drawX + 6,
                    drawY + 6,
                    TILE_SIZE - 12,
                    TILE_SIZE - 12
            );

            gc.setFill(Color.RED);
            double hpPercent = (double) skeleton.hp / skeleton.maxHp;
            gc.fillRect(drawX + 4, drawY + 2, (TILE_SIZE - 8) * hpPercent, 4);
        }
    }

    private void drawPlayer(GraphicsContext gc) {
        int drawX = playerX * TILE_SIZE;
        int drawY = playerY * TILE_SIZE + HUD_HEIGHT;

        gc.setFill(Color.DODGERBLUE);
        gc.fillRect(
                drawX + 4,
                drawY + 4,
                TILE_SIZE - 8,
                TILE_SIZE - 8
        );

        gc.setFill(Color.YELLOW);

        int centerX = drawX + TILE_SIZE / 2;
        int centerY = drawY + TILE_SIZE / 2;

        gc.fillOval(
                centerX + facingDx * 8 - 3,
                centerY + facingDy * 8 - 3,
                6,
                6
        );
    }

    private static class Skeleton {
        int x;
        int y;

        int hp = 40;
        int maxHp = 40;
        int damage = 10;

        long lastAttackTime = 0;
        long attackCooldown = 1000;

        Skeleton(int x, int y) {
            this.x = x;
            this.y = y;
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}