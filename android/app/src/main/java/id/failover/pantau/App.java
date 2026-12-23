package id.failover.pantau;

import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import id.failover.pantau.core.Perangkat;
import id.failover.pantau.core.Ssh;

/** Daftar mini PC dan koneksinya. Semua koneksi dilepas begitu aplikasi tidak terlihat lagi. */
public class App extends Application {
    private final Map<String, Ssh> koneksi = new HashMap<>();
    private final ExecutorService kerja = Executors.newCachedThreadPool();
    private List<Perangkat> daftar;
    private byte[] kunci;
    private volatile int terlihat;
    final Handler utama = new Handler(Looper.getMainLooper());
    private List<Pantauan> pantauan;
    private final Set<Runnable> pendengar = new LinkedHashSet<>();

    static App dari(Context c) {
        return (App) c.getApplicationContext();
    }

    @Override
    public void onCreate() {
        super.onCreate();
        registerActivityLifecycleCallbacks(new ActivityLifecycleCallbacks() {
            @Override public void onActivityStarted(Activity a) {
                if (terlihat++ == 0) for (Pantauan t : pantauan()) t.mulai();
            }

            @Override public void onActivityStopped(Activity a) {
                if (--terlihat > 0) return;
                for (Pantauan t : pantauan()) t.berhenti();
                latar(App.this::lepasSemua);
            }

            @Override public void onActivityCreated(Activity a, Bundle b) { }
            @Override public void onActivityResumed(Activity a) { }
            @Override public void onActivityPaused(Activity a) { }
            @Override public void onActivitySaveInstanceState(Activity a, Bundle b) { }
            @Override public void onActivityDestroyed(Activity a) { }
        });
    }

    void latar(Runnable r) {
        kerja.execute(r);
    }

    boolean terlihat() {
        return terlihat > 0;
    }

    // ---- pantauan, hanya dari thread utama ----

    List<Pantauan> pantauan() {
        if (pantauan == null) {
            pantauan = new ArrayList<>();
            for (Perangkat p : daftar()) pantauan.add(new Pantauan(this, p));
        }
        return pantauan;
    }

    Pantauan pantauan(String id) {
        for (Pantauan t : pantauan()) if (t.p.id.equals(id)) return t;
        return null;
    }

    /** Menyusun ulang pantauan setelah daftar mini PC berubah. */
    private void pantauUlang() {
        utama.post(() -> {
            if (pantauan != null) for (Pantauan t : pantauan) t.berhenti();
            pantauan = null;
            if (terlihat()) for (Pantauan t : pantauan()) t.mulai();
            kabari();
        });
    }

    void dengar(Runnable r) {
        pendengar.add(r);
    }

    void berhentiDengar(Runnable r) {
        pendengar.remove(r);
    }

    void kabari() {
        for (Runnable r : new ArrayList<>(pendengar)) r.run();
    }

    // ---- setelan ----

    int jedaMs() {
        return pref().getInt("jeda", 5) * 1000;
    }

    SharedPreferences pref() {
        return getSharedPreferences("mini-pc", MODE_PRIVATE);
    }

    // ---- koneksi ----

    Ssh ssh(Perangkat p) throws IOException {
        byte[] k = kunci();
        synchronized (koneksi) {
            Ssh s = koneksi.get(p.id);
            if (s == null) koneksi.put(p.id, s = new Ssh(p, k, null, this::terlihat, this::simpan));
            return s;
        }
    }

    private void lepasSemua() {
        List<Ssh> semua;
        synchronized (koneksi) {
            if (terlihat()) return;
            semua = new ArrayList<>(koneksi.values());
            koneksi.clear();
        }
        for (Ssh s : semua) s.tutup();
    }

    private void lepas(String id) {
        Ssh s;
        synchronized (koneksi) {
            s = koneksi.remove(id);
        }
        if (s != null) latar(s::tutup);
    }

    /** Kunci SSH milik HP ini, dibuat sekali. Jangan dipanggil dari thread utama. */
    synchronized byte[] kunci() throws IOException {
        if (kunci != null) return kunci;
        File f = new File(getFilesDir(), "kunci");
        try {
            if (f.exists()) {
                try {
                    return kunci = Brankas.buka(Files.readAllBytes(f.toPath()));
                } catch (java.security.GeneralSecurityException e) {
                    // Keystore HP di-reset. Buat kunci baru, mini PC perlu disambungkan ulang.
                }
            }
            byte[] baru = Ssh.buatKunci();
            Files.write(f.toPath(), Brankas.kunci(baru));
            return kunci = baru;
        } catch (Exception e) {
            throw new IOException("Kunci SSH di HP tidak bisa dibuat: " + e.getMessage(), e);
        }
    }

    // ---- daftar mini PC ----

    synchronized List<Perangkat> daftar() {
        if (daftar == null) {
            daftar = new ArrayList<>();
            try {
                JSONArray a = new JSONArray(pref().getString("daftar", "[]"));
                for (int i = 0; i < a.length(); i++) {
                    JSONObject o = a.getJSONObject(i);
                    Perangkat p = new Perangkat();
                    p.id = o.getString("id");
                    p.nama = o.getString("nama");
                    p.alamat = o.getString("alamat");
                    p.lokal = o.optString("lokal");
                    p.user = o.getString("user");
                    p.hostKey = o.optString("hostKey");
                    daftar.add(p);
                }
            } catch (JSONException e) {
                daftar.clear();
            }
        }
        return new ArrayList<>(daftar);
    }

    synchronized Perangkat cari(String id) {
        for (Perangkat p : daftar()) if (p.id.equals(id)) return p;
        return null;
    }

    synchronized void pasang(Perangkat p) {
        daftar();
        int di = -1;
        for (int i = 0; i < daftar.size(); i++) if (daftar.get(i).id.equals(p.id)) di = i;
        if (di < 0) daftar.add(p);
        else daftar.set(di, p);
        simpan();
        lepas(p.id);
        pantauUlang();
    }

    synchronized void hapus(String id) {
        daftar();
        daftar.removeIf(p -> p.id.equals(id));
        simpan();
        lepas(id);
        pantauUlang();
    }

    private synchronized void simpan() {
        JSONArray a = new JSONArray();
        try {
            for (Perangkat p : daftar) {
                a.put(new JSONObject().put("id", p.id).put("nama", p.nama).put("alamat", p.alamat)
                        .put("lokal", p.lokal).put("user", p.user).put("hostKey", p.hostKey));
            }
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
        pref().edit().putString("daftar", a.toString()).apply();
    }
}
