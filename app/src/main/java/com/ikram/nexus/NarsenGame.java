package com.ikram.nexus;

// NARSEN-LITE v1 - NarsenGame.java
// Rombakan Space War menjadi game tarung 2D gaya Naruto Senki:
// Madara (pemain) vs Madara (CPU) di satu arena. Gerak kiri/kanan, lompat,
// combo pukulan, Katon (proyektil api) dan Mokuton (paku kayu dari tanah).
// Kontrol: tombol sentuh di layar + keyboard (A/D/W/J/K/L) untuk uji desktop.

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.Animation;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.viewport.FitViewport;
import com.badlogic.gdx.utils.viewport.Viewport;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class NarsenGame extends ApplicationAdapter {

    public static final float WORLD_W = 1280f;
    public static final float WORLD_H = 720f;
    public static final float GROUND_Y = 138f;

    private OrthographicCamera camera;
    private Viewport viewport;
    private SpriteBatch batch;
    private ShapeRenderer shapes;
    private BitmapFont font, fontBesar, fontKecil;
    private Texture whiteTex, skyTex;
    private final List<Texture> semuaTekstur = new ArrayList<Texture>();

    private Fighter.AnimSet animSet;
    private Fighter pemain, musuh;
    private final Random acak = new Random();

    // proyektil katon & efek mokuton
    private static class Proyektil {
        float x, y; int dir; Fighter pemilik; boolean mati;
    }
    private static class EfekPaku {
        float x, t; Fighter pemilik; boolean sudahKena;
    }
    private final Array<Proyektil> proyektils = new Array<Proyektil>();
    private final Array<EfekPaku> pakus = new Array<EfekPaku>();

    // tombol sentuh (koordinat dunia)
    private final Rectangle btnKiri = new Rectangle(36, 28, 116, 116);
    private final Rectangle btnKanan = new Rectangle(168, 28, 116, 116);
    private final Rectangle btnLompat = new Rectangle(952, 28, 116, 116);
    private final Rectangle btnPukul = new Rectangle(1096, 28, 148, 148);
    private final Rectangle btnKaton = new Rectangle(1096, 196, 116, 104);
    private final Rectangle btnMokuton = new Rectangle(952, 196, 116, 104);
    private boolean pukulLalu, lompatLalu, katonLalu, mokutonLalu, sentuhLalu;

    // keadaan ronde & AI
    private float koTimer = -1f;
    private float aiPikir = 0f, aiGerak = 0f;
    private int aiArah = 0;

    @Override
    public void create() {
        camera = new OrthographicCamera();
        viewport = new FitViewport(WORLD_W, WORLD_H, camera);
        viewport.apply();
        camera.position.set(WORLD_W / 2f, WORLD_H / 2f, 0);
        batch = new SpriteBatch();
        shapes = new ShapeRenderer();
        font = new BitmapFont();
        font.getData().setScale(2.0f);
        fontBesar = new BitmapFont();
        fontBesar.getData().setScale(5.0f);
        fontKecil = new BitmapFont();
        fontKecil.getData().setScale(1.5f);

        Pixmap pm = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
        pm.setColor(Color.WHITE); pm.fill();
        whiteTex = new Texture(pm); pm.dispose();

        skyTex = buatLangit();
        animSet = muatAnimasi();

        pemain = new Fighter(animSet, 330f, 1);
        musuh = new Fighter(animSet, 950f, -1);
        musuh.tint = new Color(1.0f, 0.72f, 0.72f, 1f); // rona merah muda: pembeda mirror match
    }

    private Texture buatLangit() {
        int h = 512;
        Pixmap pm = new Pixmap(1, h, Pixmap.Format.RGBA8888);
        Color atas = new Color(0.10f, 0.13f, 0.30f, 1f);
        Color bawah = new Color(0.85f, 0.55f, 0.30f, 1f);
        Color c = new Color();
        for (int i = 0; i < h; i++) {
            float t = i / (float) (h - 1); // i=0 bawah pixmap = horizon
            c.set(atas).lerp(bawah, (float) Math.pow(t, 1.6f));
            pm.setColor(c); pm.drawPixel(0, i);
        }
        Texture t = new Texture(pm);
        pm.dispose();
        semuaTekstur.add(t);
        return t;
    }

    private Animation<TextureRegion> muatAnim(String nama, int jumlah, float durasi, Animation.PlayMode mode) {
        Array<TextureRegion> frames = new Array<TextureRegion>();
        for (int i = 0; i < jumlah; i++) {
            Texture t = new Texture(Gdx.files.internal("sprites/madara/" + nama + "_" + i + ".png"));
            t.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest);
            semuaTekstur.add(t);
            frames.add(new TextureRegion(t));
        }
        Animation<TextureRegion> a = new Animation<TextureRegion>(durasi, frames);
        a.setPlayMode(mode);
        return a;
    }

    private Fighter.AnimSet muatAnimasi() {
        Fighter.AnimSet s = new Fighter.AnimSet();
        s.idle = muatAnim("idle", 4, 0.16f, Animation.PlayMode.LOOP);
        s.run = muatAnim("run", 10, 0.055f, Animation.PlayMode.LOOP);
        s.jump = muatAnim("jump", 6, 0.09f, Animation.PlayMode.NORMAL);
        s.attack = muatAnim("attack", 11, 0.055f, Animation.PlayMode.NORMAL);
        s.hurt = muatAnim("hurt", 9, 0.05f, Animation.PlayMode.NORMAL);
        s.down = muatAnim("down", 8, 0.11f, Animation.PlayMode.NORMAL);
        s.castK = muatAnim("castk", 8, 0.06f, Animation.PlayMode.NORMAL);
        s.castM = muatAnim("castm", 10, 0.055f, Animation.PlayMode.NORMAL);
        s.spike = muatAnim("spike", 4, 0.11f, Animation.PlayMode.NORMAL);
        Texture kt = new Texture(Gdx.files.internal("sprites/madara/katon_0.png"));
        kt.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        semuaTekstur.add(kt);
        s.katon = new TextureRegion(kt);
        return s;
    }

    // ---------- masukan ----------

    private boolean disentuh(Rectangle r) {
        for (int p = 0; p < 10; p++) {
            if (!Gdx.input.isTouched(p)) continue;
            Vector2 v = viewport.unproject(new Vector2(Gdx.input.getX(p), Gdx.input.getY(p)));
            if (r.contains(v)) return true;
        }
        return false;
    }

    private boolean adaSentuhan() {
        for (int p = 0; p < 10; p++) if (Gdx.input.isTouched(p)) return true;
        return false;
    }

    private void bacaMasukan() {
        boolean kiri = disentuh(btnKiri) || Gdx.input.isKeyPressed(Input.Keys.A);
        boolean kanan = disentuh(btnKanan) || Gdx.input.isKeyPressed(Input.Keys.D);
        int dir = (kanan ? 1 : 0) - (kiri ? 1 : 0);
        pemain.niatGerak(dir);
        if (dir != 0 && (pemain.state == Fighter.State.IDLE || pemain.state == Fighter.State.RUN))
            pemain.facing = dir;

        boolean lompat = disentuh(btnLompat) || Gdx.input.isKeyPressed(Input.Keys.W);
        if (lompat && !lompatLalu) pemain.niatLompat();
        lompatLalu = lompat;

        boolean pukul = disentuh(btnPukul) || Gdx.input.isKeyPressed(Input.Keys.J);
        if (pukul && !pukulLalu) pemain.niatSerang();
        pukulLalu = pukul;

        boolean katon = disentuh(btnKaton) || Gdx.input.isKeyPressed(Input.Keys.K);
        if (katon && !katonLalu) pemain.niatKaton();
        katonLalu = katon;

        boolean mokuton = disentuh(btnMokuton) || Gdx.input.isKeyPressed(Input.Keys.L);
        if (mokuton && !mokutonLalu) pemain.niatMokuton();
        mokutonLalu = mokuton;
    }

    // ---------- AI musuh ----------

    private void jalankanAI(float dt) {
        aiPikir -= dt;
        float dx = pemain.cx - musuh.cx;
        float jarak = Math.abs(dx);
        int kePemain = dx > 0 ? 1 : -1;

        if (aiPikir <= 0f) {
            aiPikir = 0.22f;
            aiArah = 0;
            if (musuh.state == Fighter.State.IDLE || musuh.state == Fighter.State.RUN
                    || musuh.state == Fighter.State.AIR) {
                float r = acak.nextFloat();
                if (jarak > 320f) {
                    if (r < 0.62f) aiArah = kePemain;
                    else if (r < 0.74f) { musuh.niatLompat(); aiArah = kePemain; }
                    else if (r < 0.90f) musuh.niatKaton();
                } else if (jarak > 140f) {
                    if (r < 0.55f) aiArah = kePemain;
                    else if (r < 0.72f) musuh.niatMokuton();
                    else if (r < 0.84f) musuh.niatKaton();
                    else if (r < 0.92f) { musuh.niatLompat(); aiArah = kePemain; }
                } else {
                    if (r < 0.62f) musuh.niatSerang();
                    else if (r < 0.74f) aiArah = -kePemain;
                    else if (r < 0.82f) musuh.niatLompat();
                }
            }
        }
        musuh.niatGerak(aiArah);
        if (aiArah != 0 && (musuh.state == Fighter.State.IDLE || musuh.state == Fighter.State.RUN))
            musuh.facing = aiArah;
    }

    // ---------- logika pertarungan ----------

    private void hadapkan() {
        if (pemain.state == Fighter.State.IDLE || pemain.state == Fighter.State.RUN)
            pemain.facing = musuh.cx >= pemain.cx ? 1 : -1;
        if (musuh.state == Fighter.State.IDLE || musuh.state == Fighter.State.RUN)
            musuh.facing = pemain.cx >= musuh.cx ? 1 : -1;
    }

    private void cekPukulan(Fighter penyerang, Fighter korban) {
        if (!penyerang.seranganAktif() || korban.state == Fighter.State.DEAD) return;
        float dx = korban.cx - penyerang.cx;
        if (Math.abs(dx) <= 122f && Math.signum(dx) == penyerang.facing
                && Math.abs(korban.y - penyerang.y) < 95f) {
            korban.kenaHit(6f, penyerang.facing, 250f);
            penyerang.tandaiSeranganKena();
        }
    }

    private void munculkanJutsu(Fighter f, Fighter lawan) {
        if (f.saatnyaKaton()) {
            Proyektil p = new Proyektil();
            p.x = f.cx + f.facing * 55f;
            p.y = f.y + 82f;
            p.dir = f.facing;
            p.pemilik = f;
            proyektils.add(p);
        }
        if (f.saatnyaMokuton()) {
            EfekPaku e = new EfekPaku();
            float target = lawan.cx;
            float dx = target - f.cx;
            if (Math.abs(dx) > 430f) target = f.cx + Math.signum(dx) * 300f;
            e.x = target; e.t = 0f; e.pemilik = f;
            pakus.add(e);
        }
    }

    private void perbaruiEfek(float dt) {
        for (Proyektil p : proyektils) {
            p.x += p.dir * 640f * dt;
            Fighter korban = p.pemilik == pemain ? musuh : pemain;
            if (korban.state != Fighter.State.DEAD
                    && Math.abs(p.x - korban.cx) < 58f
                    && korban.y < p.y && p.y < korban.y + Fighter.TINGGI) {
                korban.kenaHit(12f, p.dir, 190f);
                p.mati = true;
            }
            if (p.x < -80f || p.x > WORLD_W + 80f) p.mati = true;
        }
        for (int i = proyektils.size - 1; i >= 0; i--)
            if (proyektils.get(i).mati) proyektils.removeIndex(i);

        for (EfekPaku e : pakus) {
            e.t += dt;
            Fighter korban = e.pemilik == pemain ? musuh : pemain;
            if (!e.sudahKena && e.t >= 0.16f && e.t <= 0.44f
                    && korban.state != Fighter.State.DEAD
                    && korban.onGround && Math.abs(korban.cx - e.x) < 62f) {
                korban.kenaHit(10f, korban.cx >= e.x ? 1 : -1, 150f);
                e.sudahKena = true;
            }
        }
        for (int i = pakus.size - 1; i >= 0; i--)
            if (pakus.get(i).t > 0.55f) pakus.removeIndex(i);
    }

    private void resetRonde() {
        pemain.reset(330f, 1);
        musuh.reset(950f, -1);
        proyektils.clear();
        pakus.clear();
        koTimer = -1f;
    }

    // ---------- gambar ----------

    private void gambarArena() {
        batch.begin();
        batch.draw(skyTex, 0, 0, WORLD_W, WORLD_H);
        batch.end();
        shapes.begin(ShapeRenderer.ShapeType.Filled);
        shapes.setColor(0.98f, 0.85f, 0.60f, 1f);
        shapes.circle(1055f, 585f, 44f);                       // bulan sore
        shapes.setColor(0.16f, 0.11f, 0.08f, 1f);
        shapes.rect(0, 0, WORLD_W, GROUND_Y);                  // tanah
        shapes.setColor(0.30f, 0.22f, 0.13f, 1f);
        shapes.rect(0, GROUND_Y - 10f, WORLD_W, 10f);          // bibir tanah
        shapes.end();
    }

    private void gambarBar(Fighter f, float x, boolean cermin, String nama) {
        float w = 500f, yHp = WORLD_H - 58f, yCk = WORLD_H - 88f;
        shapes.begin(ShapeRenderer.ShapeType.Filled);
        shapes.setColor(0.05f, 0.05f, 0.08f, 1f);
        shapes.rect(x - 4, yHp - 4, w + 8, 30);
        shapes.rect(x - 4, yCk - 4, w + 8, 20);
        float fh = Math.max(0f, f.hp / 100f);
        shapes.setColor(fh > 0.5f ? Color.GREEN : fh > 0.25f ? Color.YELLOW : Color.RED);
        if (cermin) shapes.rect(x + w * (1f - fh), yHp, w * fh, 22);
        else shapes.rect(x, yHp, w * fh, 22);
        float fc = Math.max(0f, f.chakra / 100f);
        shapes.setColor(0.25f, 0.55f, 1f, 1f);
        if (cermin) shapes.rect(x + w * (1f - fc), yCk, w * fc, 12);
        else shapes.rect(x, yCk, w * fc, 12);
        shapes.end();
        batch.begin();
        font.setColor(Color.WHITE);
        GlyphLayout gl = new GlyphLayout(font, nama);
        if (cermin) font.draw(batch, nama, x + w - gl.width, WORLD_H - 12f);
        else font.draw(batch, nama, x + 4f, WORLD_H - 12f);
        batch.end();
    }

    private void gambarTombol(Rectangle r, String label, boolean aktif) {
        shapes.begin(ShapeRenderer.ShapeType.Filled);
        shapes.setColor(aktif ? new Color(1f, 0.8f, 0.3f, 0.60f) : new Color(0.05f, 0.05f, 0.10f, 0.55f));
        shapes.rect(r.x, r.y, r.width, r.height);
        shapes.end();
        batch.begin();
        fontKecil.setColor(Color.WHITE);
        GlyphLayout gl = new GlyphLayout(fontKecil, label);
        fontKecil.draw(batch, label, r.x + (r.width - gl.width) / 2f, r.y + r.height / 2f + gl.height / 2f);
        batch.end();
    }

    @Override
    public void render() {
        float dt = Math.min(Gdx.graphics.getDeltaTime(), 1f / 30f);

        boolean selesai = pemain.state == Fighter.State.DEAD || musuh.state == Fighter.State.DEAD;
        if (selesai) {
            if (koTimer < 0f) koTimer = 0f; else koTimer += dt;
            boolean sentuh = adaSentuhan();
            if (koTimer > 1.4f && sentuh && !sentuhLalu) resetRonde();
            sentuhLalu = sentuh;
        } else {
            bacaMasukan();
            jalankanAI(dt);
        }
        hadapkan();
        pemain.update(dt);
        musuh.update(dt);
        munculkanJutsu(pemain, musuh);
        munculkanJutsu(musuh, pemain);
        cekPukulan(pemain, musuh);
        cekPukulan(musuh, pemain);
        perbaruiEfek(dt);

        Gdx.gl.glClearColor(0f, 0f, 0f, 1f);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
        Gdx.gl.glEnable(GL20.GL_BLEND);
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        camera.update();
        batch.setProjectionMatrix(camera.combined);
        shapes.setProjectionMatrix(camera.combined);

        gambarArena();

        // efek paku di belakang petarung
        batch.begin();
        for (EfekPaku e : pakus) {
            TextureRegion fr = animSet.spike.getKeyFrame(e.t, false);
            float h = 128f, w = h * fr.getRegionWidth() / (float) fr.getRegionHeight();
            batch.draw(fr, e.x - w / 2f, GROUND_Y, w, h);
        }
        batch.end();

        batch.begin();
        pemain.draw(batch);
        musuh.draw(batch);
        batch.end();

        // proyektil katon: blending aditif supaya hitamnya hilang
        batch.begin();
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
        for (Proyektil p : proyektils) {
            TextureRegion fr = animSet.katon;
            float w = 168f, h = 66f;
            if (p.dir == 1) batch.draw(fr, p.x - w / 2f, p.y - h / 2f, w, h);
            else batch.draw(fr, p.x + w / 2f, p.y - h / 2f, -w, h);
        }
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        batch.end();

        gambarBar(pemain, 40f, false, "MADARA");
        gambarBar(musuh, WORLD_W - 540f, true, "MADARA (CPU)");

        gambarTombol(btnKiri, "<", disentuh(btnKiri));
        gambarTombol(btnKanan, ">", disentuh(btnKanan));
        gambarTombol(btnLompat, "LOMPAT", disentuh(btnLompat));
        gambarTombol(btnPukul, "PUKUL", disentuh(btnPukul));
        gambarTombol(btnKaton, "KATON", disentuh(btnKaton));
        gambarTombol(btnMokuton, "MOKU", disentuh(btnMokuton));

        if (selesai) {
            batch.begin();
            fontBesar.setColor(1f, 0.35f, 0.2f, 1f);
            GlyphLayout gko = new GlyphLayout(fontBesar, "K.O.");
            fontBesar.draw(batch, "K.O.", (WORLD_W - gko.width) / 2f, 480f);
            font.setColor(Color.WHITE);
            if (koTimer > 1.4f) {
                GlyphLayout gl2 = new GlyphLayout(font, "Sentuh layar untuk main lagi");
                font.draw(batch, "Sentuh layar untuk main lagi", (WORLD_W - gl2.width) / 2f, 400f);
            }
            batch.end();
        }
    }

    @Override
    public void resize(int width, int height) {
        viewport.update(width, height);
    }

    @Override
    public void dispose() {
        batch.dispose();
        shapes.dispose();
        font.dispose();
        fontBesar.dispose();
        fontKecil.dispose();
        whiteTex.dispose();
        for (Texture t : semuaTekstur) t.dispose();
    }
}
