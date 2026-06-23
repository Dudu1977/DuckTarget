package com.duarte.ducktarget;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.viewport.ExtendViewport;
import com.badlogic.gdx.utils.viewport.Viewport;

public class DuckTargetGame extends ApplicationAdapter {
    private static final float WORLD_WIDTH = 16f;
    private static final float WORLD_HEIGHT = 9f;
    private static final float ROUND_SECONDS = 180f;
    private static final float RAMP_SECONDS = 120f;
    private static final float AIM_SPEED = 7.2f;
    private static final float JOYSTICK_RADIUS = 0.86f;
    private static final float FIRE_RADIUS = 0.76f;

    private OrthographicCamera camera;
    private OrthographicCamera hudCamera;
    private Viewport viewport;
    private ShapeRenderer shapes;
    private SpriteBatch batch;
    private BitmapFont font;
    private GlyphLayout layout;

    private final Array<Bird> birds = new Array<>();
    private final Vector2 touchWorld = new Vector2();
    private final Vector2 crosshair = new Vector2(8f, 4.8f);
    private final Vector2 fireButton = new Vector2();
    private final Vector2 joystickCenter = new Vector2();
    private final Vector2 joystickKnob = new Vector2();
    private final Vector2 joystickVector = new Vector2();

    private GameState state = GameState.MENU;
    private float scroll;
    private float spawnTimer;
    private float timeLeft;
    private float elapsed;
    private float shotCooldown;
    private float flashTimer;
    private int joystickPointer = -1;
    private int score;
    private int combo;
    private int shots;
    private int hits;
    private int protectedHits;

    @Override
    public void create() {
        camera = new OrthographicCamera();
        hudCamera = new OrthographicCamera();
        viewport = new ExtendViewport(WORLD_WIDTH, WORLD_HEIGHT, camera);
        shapes = new ShapeRenderer();
        batch = new SpriteBatch();
        font = new BitmapFont();
        layout = new GlyphLayout();
        Gdx.input.setInputProcessor(new GameInput());
        Gdx.graphics.setContinuousRendering(true);
        if (Gdx.graphics.getWidth() > 0 && Gdx.graphics.getHeight() > 0) {
            resize(Gdx.graphics.getWidth(), Gdx.graphics.getHeight());
        }
        resetRound();
        state = GameState.MENU;
    }

    @Override
    public void render() {
        float delta = Math.min(Gdx.graphics.getDeltaTime(), 1f / 30f);
        updateControlAnchors();
        update(delta);

        Gdx.gl.glClearColor(0.48f, 0.78f, 1f, 1f);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);

        viewport.apply();
        shapes.setProjectionMatrix(camera.combined);
        drawWorld();
        drawBirds();
        if (state != GameState.MENU) {
            drawCrosshair();
        }
        drawControls();
        drawHud();
    }

    @Override
    public void resize(int width, int height) {
        viewport.update(width, height, true);
        hudCamera.setToOrtho(false, width, height);
        updateControlAnchors();
        setCrosshair(crosshair.x, crosshair.y);
    }

    @Override
    public void dispose() {
        shapes.dispose();
        batch.dispose();
        font.dispose();
    }

    private void update(float delta) {
        scroll += delta * MathUtils.lerp(0.85f, 1.55f, difficulty());
        shotCooldown = Math.max(0f, shotCooldown - delta);
        flashTimer = Math.max(0f, flashTimer - delta);

        if (state == GameState.PLAYING && joystickPointer != -1) {
            setCrosshair(
                crosshair.x + joystickVector.x * AIM_SPEED * delta,
                crosshair.y + joystickVector.y * AIM_SPEED * delta
            );
        }

        if (state != GameState.PLAYING) {
            animateMenu(delta);
            return;
        }

        elapsed += delta;
        timeLeft = Math.max(0f, timeLeft - delta);
        spawnTimer -= delta;

        if (spawnTimer <= 0f) {
            if (birds.size < maxActiveBirds()) {
                spawnBird(false);
                float pace = spawnPace();
                spawnTimer = MathUtils.random(pace * 0.72f, pace * 1.28f);
            } else {
                spawnTimer = 0.2f;
            }
        }

        updateBirds(delta);

        if (timeLeft <= 0f) {
            state = GameState.GAME_OVER;
            resetJoystick();
        }
    }

    private void animateMenu(float delta) {
        spawnTimer -= delta;
        if (spawnTimer <= 0f && birds.size < 4) {
            spawnBird(true);
            spawnTimer = MathUtils.random(1.3f, 2.2f);
        }
        updateBirds(delta);
    }

    private void updateBirds(float delta) {
        for (int index = birds.size - 1; index >= 0; index--) {
            Bird bird = birds.get(index);
            bird.update(delta);
            if (bird.x < worldLeft() - 2.6f || bird.x > worldRight() + 2.6f || bird.y < worldBottom() - 2f
                || bird.y > worldTop() + 2.2f) {
                birds.removeIndex(index);
            }
        }
    }

    private void resetRound() {
        birds.clear();
        score = 0;
        combo = 0;
        shots = 0;
        hits = 0;
        protectedHits = 0;
        elapsed = 0f;
        timeLeft = ROUND_SECONDS;
        shotCooldown = 0f;
        flashTimer = 0f;
        spawnTimer = 0.35f;
        resetJoystick();
        setCrosshair(camera.position.x, camera.position.y + 0.3f);
    }

    private void startRound() {
        resetRound();
        state = GameState.PLAYING;
    }

    private float difficulty() {
        if (state == GameState.MENU) return 0.35f;
        return MathUtils.clamp(elapsed / RAMP_SECONDS, 0f, 1f);
    }

    private float speedScale() {
        return MathUtils.lerp(0.5f, 1f, difficulty());
    }

    private float spawnPace() {
        return MathUtils.lerp(2.15f, 0.48f, difficulty());
    }

    private int maxActiveBirds() {
        return MathUtils.round(MathUtils.lerp(3f, 9f, difficulty()));
    }

    private void spawnBird(boolean menuBird) {
        float d = difficulty();
        int roll = MathUtils.random(99);
        int protectedChance = menuBird ? 10 : MathUtils.round(MathUtils.lerp(8f, 22f, d));

        BirdType type;
        if (roll < protectedChance) {
            type = MathUtils.randomBoolean(0.55f) ? BirdType.SWALLOW : BirdType.STORK;
        } else if (roll < protectedChance + 8) {
            type = BirdType.DUCK_GOLD;
        } else if (roll < protectedChance + 30) {
            type = BirdType.DUCK_FAST;
        } else {
            type = BirdType.DUCK_NORMAL;
        }

        float y = MathUtils.random(worldBottom() + 2.05f, worldTop() - 1.25f);
        float speed = MathUtils.random(type.minSpeed, type.maxSpeed) * speedScale();
        if (menuBird) speed *= 0.85f;
        birds.add(new Bird(worldRight() + MathUtils.random(0.45f, 2.4f), y, -speed, type));
    }

    private void shoot() {
        if (state != GameState.PLAYING || shotCooldown > 0f) return;
        shots++;
        shotCooldown = 0.22f;
        flashTimer = 0.08f;

        Bird best = null;
        float bestDistance = Float.MAX_VALUE;
        for (Bird bird : birds) {
            if (bird.hit || bird.scared) continue;
            float distance = Vector2.dst(crosshair.x, crosshair.y, bird.x, bird.y);
            if (distance <= bird.hitRadius() && distance < bestDistance) {
                best = bird;
                bestDistance = distance;
            }
        }

        if (best == null) {
            combo = 0;
            return;
        }

        if (best.type.protectedSpecies) {
            best.scared = true;
            protectedHits++;
            combo = 0;
            score += best.type.scoreValue;
            return;
        }

        best.hit = true;
        best.fallSpeed = 1.2f;
        hits++;
        combo++;
        float accuracy = 1f - bestDistance / best.hitRadius();
        int centerBonus = Math.round(accuracy * 10f);
        int comboBonus = Math.min(combo - 1, 8) * 2;
        score += best.type.scoreValue + centerBonus + comboBonus;
    }

    private void drawWorld() {
        float left = worldLeft();
        float right = worldRight();
        float bottom = worldBottom();
        float top = worldTop();
        float width = right - left;
        float height = top - bottom;

        shapes.begin(ShapeRenderer.ShapeType.Filled);

        shapes.setColor(0.55f, 0.82f, 1f, 1f);
        shapes.rect(left, bottom, width, height);

        drawCloud(left + wrap(3f - scroll * 0.25f, width + 4f) - 2f, top - 1.15f, 1.1f);
        drawCloud(left + wrap(10f - scroll * 0.18f, width + 4f) - 2f, top - 1.72f, 0.85f);
        drawCloud(left + wrap(17f - scroll * 0.22f, width + 4f) - 2f, top - 0.85f, 1.25f);

        shapes.setColor(0.36f, 0.66f, 0.34f, 1f);
        shapes.ellipse(left - 2f, bottom - 1.18f, width * 0.62f, height * 0.43f);
        shapes.setColor(0.42f, 0.72f, 0.39f, 1f);
        shapes.ellipse(left + width * 0.33f, bottom - 1.05f, width * 0.72f, height * 0.45f);

        shapes.setColor(0.24f, 0.55f, 0.24f, 1f);
        shapes.rect(left, bottom, width, 1.15f);
        int reeds = MathUtils.ceil(width / 0.65f);
        for (int i = 0; i < reeds; i++) {
            float x = left + wrap(i * 0.82f - scroll * 2.6f, width + 1.2f);
            float h = 0.45f + (i % 5) * 0.09f;
            shapes.rectLine(x, bottom + 0.88f, x + 0.18f, bottom + 0.88f + h, 0.04f);
        }

        shapes.end();
    }

    private void drawCloud(float x, float y, float scale) {
        shapes.setColor(1f, 1f, 1f, 0.94f);
        shapes.ellipse(x, y, 1.1f * scale, 0.42f * scale);
        shapes.ellipse(x + 0.55f * scale, y + 0.12f * scale, 1.0f * scale, 0.48f * scale);
        shapes.ellipse(x - 0.55f * scale, y + 0.08f * scale, 0.9f * scale, 0.4f * scale);
    }

    private void drawBirds() {
        shapes.begin(ShapeRenderer.ShapeType.Filled);
        for (Bird bird : birds) {
            bird.draw(shapes);
        }
        shapes.end();
    }

    private void drawCrosshair() {
        float x = crosshair.x;
        float y = crosshair.y;

        shapes.begin(ShapeRenderer.ShapeType.Filled);
        shapes.setColor(0f, 0f, 0f, 0.9f);
        shapes.rect(x - 0.68f, y - 0.025f, 0.48f, 0.05f);
        shapes.rect(x + 0.2f, y - 0.025f, 0.48f, 0.05f);
        shapes.rect(x - 0.025f, y - 0.68f, 0.05f, 0.48f);
        shapes.rect(x - 0.025f, y + 0.2f, 0.05f, 0.48f);
        shapes.circle(x, y, 0.055f, 18);
        shapes.setColor(1f, 1f, 1f, 0.92f);
        shapes.rect(x - 0.58f, y - 0.012f, 0.34f, 0.024f);
        shapes.rect(x + 0.24f, y - 0.012f, 0.34f, 0.024f);
        shapes.rect(x - 0.012f, y - 0.58f, 0.024f, 0.34f);
        shapes.rect(x - 0.012f, y + 0.24f, 0.024f, 0.34f);
        if (flashTimer > 0f) {
            shapes.setColor(1f, 0.9f, 0.16f, 0.8f);
            shapes.circle(x, y, 0.2f, 24);
        }
        shapes.end();

        shapes.begin(ShapeRenderer.ShapeType.Line);
        shapes.setColor(0f, 0f, 0f, 1f);
        shapes.circle(x, y, 0.42f, 48);
        shapes.circle(x, y, 0.43f, 48);
        shapes.setColor(1f, 1f, 1f, 1f);
        shapes.circle(x, y, 0.36f, 48);
        shapes.end();
    }

    private void drawControls() {
        shapes.begin(ShapeRenderer.ShapeType.Filled);

        shapes.setColor(0.06f, 0.1f, 0.14f, 0.72f);
        shapes.circle(joystickCenter.x, joystickCenter.y, JOYSTICK_RADIUS, 52);
        shapes.setColor(0.42f, 0.62f, 0.92f, 0.82f);
        shapes.circle(joystickKnob.x, joystickKnob.y, 0.34f, 40);
        shapes.setColor(0.92f, 0.97f, 1f, 0.9f);
        shapes.circle(joystickKnob.x, joystickKnob.y, 0.14f, 24);

        shapes.setColor(0.78f, 0.12f, 0.1f, 1f);
        shapes.circle(fireButton.x, fireButton.y, FIRE_RADIUS, 52);
        shapes.setColor(1f, 0.3f, 0.18f, 1f);
        shapes.circle(fireButton.x, fireButton.y, 0.54f, 52);
        shapes.end();

        shapes.begin(ShapeRenderer.ShapeType.Line);
        shapes.setColor(Color.WHITE);
        shapes.circle(fireButton.x, fireButton.y, 0.3f, 32);
        shapes.line(fireButton.x - 0.44f, fireButton.y, fireButton.x + 0.44f, fireButton.y);
        shapes.line(fireButton.x, fireButton.y - 0.44f, fireButton.x, fireButton.y + 0.44f);
        shapes.setColor(0.88f, 0.94f, 1f, 1f);
        shapes.circle(joystickCenter.x, joystickCenter.y, JOYSTICK_RADIUS, 52);
        shapes.end();
    }

    private void drawHud() {
        batch.setProjectionMatrix(hudCamera.combined);
        batch.begin();
        font.getData().setScale(1.25f);
        drawText("Pontos: " + score, 22f, Gdx.graphics.getHeight() - 24f);
        drawText("Tempo: " + MathUtils.ceil(timeLeft), 210f, Gdx.graphics.getHeight() - 24f);
        drawText("Patos: " + hits + "/" + shots, 390f, Gdx.graphics.getHeight() - 24f);
        drawText("Protegidas: " + protectedHits, 570f, Gdx.graphics.getHeight() - 24f);

        if (state == GameState.MENU) {
            drawCentered("Duck Target", 0.58f, 2.2f);
            drawCentered("Joystick para mirar. Botao vermelho para disparar.", 0.48f, 1.1f);
            drawCentered("Evita cegonhas e andorinhas.", 0.42f, 1.0f);
            drawCentered("Toca para comecar", 0.34f, 0.95f);
        } else if (state == GameState.GAME_OVER) {
            drawCentered("Fim da ronda", 0.56f, 2.0f);
            drawCentered("Pontuacao: " + score + "  |  Precisao: " + accuracyPercent() + "%", 0.47f, 1.1f);
            drawCentered("Aves protegidas atingidas: " + protectedHits, 0.41f, 0.95f);
            drawCentered("Toca para jogar outra vez", 0.34f, 0.95f);
        }
        batch.end();
    }

    private void drawText(String text, float x, float y) {
        font.setColor(0f, 0f, 0f, 0.7f);
        font.draw(batch, text, x + 2f, y - 2f);
        font.setColor(Color.WHITE);
        font.draw(batch, text, x, y);
    }

    private void drawCentered(String text, float yRatio, float scale) {
        font.getData().setScale(scale);
        layout.setText(font, text);
        float x = (Gdx.graphics.getWidth() - layout.width) / 2f;
        float y = Gdx.graphics.getHeight() * yRatio;
        drawText(text, x, y);
    }

    private int accuracyPercent() {
        if (shots == 0) return 0;
        return Math.round(hits * 100f / shots);
    }

    private Vector2 screenToWorld(int screenX, int screenY) {
        touchWorld.set(screenX, screenY);
        viewport.unproject(touchWorld);
        return touchWorld;
    }

    private void setCrosshair(float x, float y) {
        crosshair.set(
            MathUtils.clamp(x, worldLeft() + 0.75f, worldRight() - 0.75f),
            MathUtils.clamp(y, worldBottom() + 1.6f, worldTop() - 0.65f)
        );
    }

    private boolean isFireButton(Vector2 point) {
        return point.dst(fireButton) <= FIRE_RADIUS + 0.18f;
    }

    private boolean isJoystickZone(Vector2 point) {
        return point.x <= joystickCenter.x + 1.35f && point.y <= joystickCenter.y + 1.35f
            && point.dst(joystickCenter) <= JOYSTICK_RADIUS * 1.75f;
    }

    private void updateJoystick(Vector2 point) {
        joystickKnob.set(point).sub(joystickCenter);
        if (joystickKnob.len() > JOYSTICK_RADIUS) {
            joystickKnob.setLength(JOYSTICK_RADIUS);
        }
        joystickVector.set(joystickKnob).scl(1f / JOYSTICK_RADIUS);
        joystickKnob.add(joystickCenter);
    }

    private void resetJoystick() {
        joystickPointer = -1;
        joystickVector.setZero();
        joystickKnob.set(joystickCenter);
    }

    private void updateControlAnchors() {
        joystickCenter.set(worldLeft() + 1.3f, worldBottom() + 1.25f);
        fireButton.set(worldRight() - 1.3f, worldBottom() + 1.25f);
        if (joystickPointer == -1) {
            joystickKnob.set(joystickCenter);
        }
    }

    private float worldLeft() {
        return camera.position.x - camera.viewportWidth * 0.5f;
    }

    private float worldRight() {
        return camera.position.x + camera.viewportWidth * 0.5f;
    }

    private float worldBottom() {
        return camera.position.y - camera.viewportHeight * 0.5f;
    }

    private float worldTop() {
        return camera.position.y + camera.viewportHeight * 0.5f;
    }

    private float wrap(float value, float size) {
        float wrapped = value % size;
        return wrapped < 0f ? wrapped + size : wrapped;
    }

    private enum GameState {
        MENU,
        PLAYING,
        GAME_OVER
    }

    private enum BirdType {
        DUCK_NORMAL(10, false, 1.1f, 2.0f, 3.35f),
        DUCK_FAST(18, false, 1.08f, 3.7f, 4.9f),
        DUCK_GOLD(35, false, 1.12f, 2.7f, 3.7f),
        STORK(-35, true, 1.05f, 1.6f, 2.45f),
        SWALLOW(-22, true, 0.78f, 3.2f, 4.6f);

        final int scoreValue;
        final boolean protectedSpecies;
        final float size;
        final float minSpeed;
        final float maxSpeed;

        BirdType(int scoreValue, boolean protectedSpecies, float size, float minSpeed, float maxSpeed) {
            this.scoreValue = scoreValue;
            this.protectedSpecies = protectedSpecies;
            this.size = size;
            this.minSpeed = minSpeed;
            this.maxSpeed = maxSpeed;
        }
    }

    private class GameInput extends InputAdapter {
        @Override
        public boolean touchDown(int screenX, int screenY, int pointer, int button) {
            Vector2 world = screenToWorld(screenX, screenY);
            if (state == GameState.MENU || state == GameState.GAME_OVER) {
                startRound();
                return true;
            }

            if (isFireButton(world)) {
                shoot();
                return true;
            }

            if (isJoystickZone(world)) {
                joystickPointer = pointer;
                updateJoystick(world);
            }
            return true;
        }

        @Override
        public boolean touchDragged(int screenX, int screenY, int pointer) {
            if (state == GameState.PLAYING && pointer == joystickPointer) {
                updateJoystick(screenToWorld(screenX, screenY));
            }
            return true;
        }

        @Override
        public boolean touchUp(int screenX, int screenY, int pointer, int button) {
            if (pointer == joystickPointer) {
                resetJoystick();
            }
            return true;
        }
    }

    private static class Bird {
        final BirdType type;
        final float wave;
        float x;
        float y;
        float vx;
        float phase;
        float fallSpeed;
        boolean hit;
        boolean scared;

        Bird(float x, float y, float vx, BirdType type) {
            this.x = x;
            this.y = y;
            this.vx = vx;
            this.type = type;
            this.wave = MathUtils.random(0.18f, 0.46f);
            this.phase = MathUtils.random(0f, MathUtils.PI2);
        }

        void update(float delta) {
            phase += delta * 7.5f;
            if (hit) {
                y -= fallSpeed * delta;
                fallSpeed += delta * 4.2f;
                x += vx * delta * 0.25f;
            } else if (scared) {
                x += vx * delta * 1.1f;
                y += (1.4f + Math.abs(vx) * 0.12f) * delta;
            } else {
                x += vx * delta;
                y += MathUtils.sin(phase) * wave * delta;
            }
        }

        float hitRadius() {
            if (type == BirdType.STORK) return 0.68f * type.size;
            if (type == BirdType.SWALLOW) return 0.46f;
            return (type == BirdType.DUCK_FAST ? 0.52f : 0.6f) * type.size;
        }

        void draw(ShapeRenderer shapes) {
            switch (type) {
                case STORK:
                    drawStork(shapes);
                    break;
                case SWALLOW:
                    drawSwallow(shapes);
                    break;
                default:
                    drawDuck(shapes);
                    break;
            }
        }

        private void drawDuck(ShapeRenderer shapes) {
            float s = type.size;
            float flap = MathUtils.sin(phase) * 0.18f * s;
            Color body = type == BirdType.DUCK_GOLD ? new Color(1f, 0.74f, 0.18f, 1f) :
                type == BirdType.DUCK_FAST ? new Color(0.2f, 0.5f, 0.88f, 1f) :
                    new Color(0.2f, 0.58f, 0.32f, 1f);

            shapes.setColor(body);
            shapes.ellipse(x - 0.42f * s, y - 0.23f * s, 0.86f * s, 0.48f * s);
            shapes.circle(x + 0.35f * s, y + 0.18f * s, 0.23f * s, 24);

            shapes.setColor(body.r * 0.72f, body.g * 0.72f, body.b * 0.72f, 1f);
            shapes.ellipse(x - 0.22f * s, y - 0.05f * s + flap, 0.5f * s, 0.25f * s);

            shapes.setColor(1f, 0.56f, 0.08f, 1f);
            shapes.triangle(x + 0.55f * s, y + 0.17f * s, x + 0.88f * s, y + 0.28f * s, x + 0.88f * s, y + 0.09f * s);

            shapes.setColor(Color.WHITE);
            shapes.circle(x + 0.42f * s, y + 0.25f * s, 0.055f * s, 12);
            shapes.setColor(Color.BLACK);
            shapes.circle(x + 0.44f * s, y + 0.25f * s, 0.025f * s, 10);

            if (hit) {
                shapes.setColor(1f, 0.22f, 0.16f, 0.88f);
                shapes.circle(x, y + 0.1f * s, 0.08f * s, 12);
            }
        }

        private void drawStork(ShapeRenderer shapes) {
            float s = type.size;
            float flap = MathUtils.sin(phase) * 0.22f * s;
            shapes.setColor(0.96f, 0.96f, 0.9f, 1f);
            shapes.ellipse(x - 0.48f * s, y - 0.18f * s, 1.12f * s, 0.36f * s);
            shapes.circle(x + 0.48f * s, y + 0.12f * s, 0.18f * s, 20);
            shapes.setColor(0.08f, 0.1f, 0.12f, 1f);
            shapes.ellipse(x - 0.2f * s, y - 0.04f * s + flap, 0.54f * s, 0.18f * s);
            shapes.setColor(0.92f, 0.2f, 0.08f, 1f);
            shapes.triangle(x + 0.62f * s, y + 0.11f * s, x + 1.06f * s, y + 0.2f * s, x + 1.06f * s, y + 0.04f * s);
            shapes.rectLine(x - 0.15f * s, y - 0.34f * s, x - 0.04f * s, y - 0.82f * s, 0.025f * s);
            shapes.rectLine(x + 0.08f * s, y - 0.32f * s, x + 0.18f * s, y - 0.78f * s, 0.025f * s);
            shapes.setColor(Color.BLACK);
            shapes.circle(x + 0.54f * s, y + 0.17f * s, 0.025f * s, 10);
        }

        private void drawSwallow(ShapeRenderer shapes) {
            float s = type.size;
            float flap = MathUtils.sin(phase) * 0.16f * s;
            shapes.setColor(0.08f, 0.12f, 0.18f, 1f);
            shapes.ellipse(x - 0.34f * s, y - 0.14f * s, 0.72f * s, 0.28f * s);
            shapes.triangle(x - 0.1f * s, y + flap, x - 0.9f * s, y + 0.34f * s + flap, x - 0.32f * s, y + 0.08f * s);
            shapes.triangle(x - 0.1f * s, y - flap, x - 0.82f * s, y - 0.36f * s - flap, x - 0.3f * s, y - 0.08f * s);
            shapes.setColor(0.95f, 0.28f, 0.18f, 1f);
            shapes.triangle(x + 0.18f * s, y, x + 0.48f * s, y + 0.09f * s, x + 0.48f * s, y - 0.08f * s);
            shapes.setColor(Color.WHITE);
            shapes.circle(x + 0.11f * s, y + 0.07f * s, 0.035f * s, 10);
        }
    }
}
