package com.ikram.nexus;

// NARSEN-LITE v1 - Fighter.java
// Satu petarung tampak samping bergaya Naruto Senki: gerak, lompat,
// combo pukulan, jutsu katon (proyektil) dan mokuton (paku kayu dari tanah).
// Animasi dimuat oleh NarsenGame lalu diserahkan ke sini sebagai AnimSet,
// jadi kelas ini murni logika + gambar, tanpa urusan berkas.

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.Animation;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;

public class Fighter {

    public enum State { IDLE, RUN, AIR, ATTACK, HURT, CAST_K, CAST_M, DEAD }

    /** Kumpulan animasi satu karakter (dibagi dua petarung untuk mirror match). */
    public static class AnimSet {
        public Animation<TextureRegion> idle, run, jump, attack, hurt, down, castK, castM, spike;
        public TextureRegion katon;
    }

    public static final float TINGGI = 150f;          // tinggi gambar di dunia
    private static final float SPEED = 335f;
    private static final float JUMP_VEL = 850f;
    private static final float GRAVITY = -1950f;
    private static final float CHAKRA_REGEN = 7f;     // per detik
    public static final int BIAYA_KATON = 25;
    public static final int BIAYA_MOKUTON = 30;
    private static final float CD_KATON = 1.1f;
    private static final float CD_MOKUTON = 1.7f;

    public float cx;            // posisi tengah kaki
    public float y;             // posisi kaki (lantai arena = groundY)
    public float vx, vy;
    public int facing = 1;      // 1 = kanan, -1 = kiri
    public float hp = 100f, chakra = 60f;
    public State state = State.IDLE;
    public float stateTime = 0f;
    public boolean onGround = true;
    public Color tint = new Color(Color.WHITE);

    private final AnimSet anim;
    private boolean attackHasHit;
    private boolean castSpawned;
    private float cdKaton = 0f, cdMokuton = 0f;

    public Fighter(AnimSet anim, float startX, int facing) {
        this.anim = anim;
        this.cx = startX;
        this.facing = facing;
        this.y = NarsenGame.GROUND_Y;
    }

    public void reset(float startX, int facing) {
        cx = startX; this.facing = facing;
        y = NarsenGame.GROUND_Y;
        vx = vy = 0f;
        hp = 100f; chakra = 60f;
        state = State.IDLE; stateTime = 0f;
        cdKaton = cdMokuton = 0f;
        onGround = true;
    }

    // ---------- niat dari pengendali (pemain / AI) ----------

    public void niatGerak(int dir) {
        if (state == State.IDLE || state == State.RUN) {
            vx = dir * SPEED;
            state = dir != 0 ? State.RUN : State.IDLE;
        } else if (state == State.AIR) {
            vx = dir * SPEED;
        }
    }

    public boolean niatLompat() {
        if (!onGround) return false;
        if (state == State.IDLE || state == State.RUN) {
            vy = JUMP_VEL; onGround = false; state = State.AIR; stateTime = 0f;
            return true;
        }
        return false;
    }

    public boolean niatSerang() {
        if (state == State.IDLE || state == State.RUN || state == State.AIR) {
            state = State.ATTACK; stateTime = 0f; vx = 0f; attackHasHit = false;
            return true;
        }
        return false;
    }

    public boolean niatKaton() {
        if (chakra < BIAYA_KATON || cdKaton > 0f) return false;
        if (state == State.IDLE || state == State.RUN) {
            chakra -= BIAYA_KATON; cdKaton = CD_KATON;
            state = State.CAST_K; stateTime = 0f; vx = 0f; castSpawned = false;
            return true;
        }
        return false;
    }

    public boolean niatMokuton() {
        if (chakra < BIAYA_MOKUTON || cdMokuton > 0f) return false;
        if (state == State.IDLE || state == State.RUN) {
            chakra -= BIAYA_MOKUTON; cdMokuton = CD_MOKUTON;
            state = State.CAST_M; stateTime = 0f; vx = 0f; castSpawned = false;
            return true;
        }
        return false;
    }

    // ---------- kejadian untuk NarsenGame ----------

    /** true sekali saja pada saat proyektil katon harus dimunculkan. */
    public boolean saatnyaKaton() {
        if (state == State.CAST_K && !castSpawned && stateTime >= 0.24f) {
            castSpawned = true; return true;
        }
        return false;
    }

    /** true sekali saja pada saat paku mokuton harus dimunculkan. */
    public boolean saatnyaMokuton() {
        if (state == State.CAST_M && !castSpawned && stateTime >= 0.30f) {
            castSpawned = true; return true;
        }
        return false;
    }

    /** Serangan biasa sedang di bingkai aktif dan belum mengenai siapa pun. */
    public boolean seranganAktif() {
        if (state != State.ATTACK || attackHasHit) return false;
        int f = anim.attack.getKeyFrameIndex(stateTime);
        return f >= 4 && f <= 6;
    }

    public void tandaiSeranganKena() { attackHasHit = true; }

    public void kenaHit(float dmg, int arahDorongan, float kekuatan) {
        if (state == State.DEAD) return;
        hp -= dmg;
        if (hp <= 0f) {
            hp = 0f; state = State.DEAD; stateTime = 0f; vx = 0f;
            return;
        }
        state = State.HURT; stateTime = 0f;
        vx = arahDorongan * kekuatan;
    }

    // ---------- perbarui & gambar ----------

    public void update(float dt) {
        stateTime += dt;
        if (cdKaton > 0f) cdKaton -= dt;
        if (cdMokuton > 0f) cdMokuton -= dt;
        if (state != State.DEAD) chakra = Math.min(100f, chakra + CHAKRA_REGEN * dt);

        // gravitasi + gerak
        if (!onGround) vy += GRAVITY * dt;
        cx += vx * dt;
        y += vy * dt;
        if (y <= NarsenGame.GROUND_Y) {
            y = NarsenGame.GROUND_Y; vy = 0f;
            if (!onGround) {
                onGround = true;
                if (state == State.AIR) { state = State.IDLE; stateTime = 0f; }
            }
        }
        if (cx < 60f) cx = 60f;
        if (cx > NarsenGame.WORLD_W - 60f) cx = NarsenGame.WORLD_W - 60f;

        // gesekan tanah saat tidak dikendalikan penuh
        if (onGround && (state == State.HURT || state == State.IDLE)) vx *= 0.8f;

        // akhir keadaan berdurasi
        switch (state) {
            case ATTACK: if (anim.attack.isAnimationFinished(stateTime)) pulih(); break;
            case CAST_K: if (anim.castK.isAnimationFinished(stateTime)) pulih(); break;
            case CAST_M: if (anim.castM.isAnimationFinished(stateTime)) pulih(); break;
            case HURT:   if (stateTime >= 0.34f) pulih(); break;
            default: break;
        }
    }

    private void pulih() {
        if (state == State.DEAD) return;
        state = onGround ? State.IDLE : State.AIR;
        stateTime = 0f; vx = 0f;
    }

    private Animation<TextureRegion> animSekarang() {
        switch (state) {
            case RUN: return anim.run;
            case AIR: return anim.jump;
            case ATTACK: return anim.attack;
            case HURT: return anim.hurt;
            case CAST_K: return anim.castK;
            case CAST_M: return anim.castM;
            case DEAD: return anim.down;
            default: return anim.idle;
        }
    }

    public void draw(SpriteBatch batch) {
        Animation<TextureRegion> a = animSekarang();
        boolean loop = state == State.IDLE || state == State.RUN;
        TextureRegion frame = a.getKeyFrame(stateTime, loop);
        float h = TINGGI;
        float w = h * frame.getRegionWidth() / (float) frame.getRegionHeight();
        batch.setColor(tint);
        if (facing == 1) batch.draw(frame, cx - w / 2f, y, w, h);
        else batch.draw(frame, cx + w / 2f, y, -w, h);
        batch.setColor(Color.WHITE);
    }

    /** Lebar kotak tubuh untuk uji tabrakan pukulan. */
    public float jangkauanTubuh() { return 40f; }
}
