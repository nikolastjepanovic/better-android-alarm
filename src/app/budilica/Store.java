package app.budilica;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Sva pohrana ide u "device protected" spremnik, tako da su alarmi dostupni
 * i odmah nakon paljenja mobitela, prije nego što ga korisnik otključa.
 * Koristi se commit() (sinkrono) da podaci prežive nagli nestanak struje.
 */
final class Store {
    private Store() {}

    static final class Alarm {
        int id = -1, hour = 7, minute = 0, days = 0, difficulty = 0, tasks = 1;
        int ringMinutes = 0; // koliko dugo zvoni ako ga nitko ne ugasi; 0 = dok se ne ugasi
        String label = "", sound = "zvono", soundUri = null, soundName = null;
        boolean enabled = true, quiz = true, vibrate = true;
        long nextTrigger = 0;

        JSONObject toJson() throws JSONException {
            JSONObject o = new JSONObject();
            o.put("id", id).put("hour", hour).put("minute", minute).put("days", days)
                    .put("difficulty", difficulty).put("tasks", tasks).put("label", label)
                    .put("sound", sound).put("enabled", enabled).put("quiz", quiz)
                    .put("vibrate", vibrate).put("next", nextTrigger).put("ringMin", ringMinutes);
            if (soundUri != null) o.put("soundUri", soundUri);
            if (soundName != null) o.put("soundName", soundName);
            return o;
        }

        static Alarm from(JSONObject o) {
            Alarm a = new Alarm();
            a.id = o.optInt("id", -1);
            a.hour = o.optInt("hour", 7);
            a.minute = o.optInt("minute", 0);
            a.days = o.optInt("days", 0);
            a.difficulty = o.optInt("difficulty", 0);
            a.tasks = o.optInt("tasks", 1);
            a.label = o.optString("label", "");
            a.sound = o.optString("sound", "zvono");
            a.soundUri = o.has("soundUri") ? o.optString("soundUri") : null;
            a.soundName = o.has("soundName") ? o.optString("soundName") : null;
            a.enabled = o.optBoolean("enabled", true);
            a.quiz = o.optBoolean("quiz", true);
            a.vibrate = o.optBoolean("vibrate", true);
            a.nextTrigger = o.optLong("next", 0);
            a.ringMinutes = Math.max(0, o.optInt("ringMin", 0));
            return a;
        }
    }

    static final class Reminder {
        int id = -1, repeat = 0; // 0 jednom, 1 dnevno, 2 tjedno, 3 mjesečno
        int anchorDay = 0; // za mjesečno ponavljanje: izvorni dan u mjesecu
        String title = "", note = "", sound = "marimba";
        long time = 0;
        boolean enabled = true, loud = false;

        JSONObject toJson() throws JSONException {
            return new JSONObject().put("id", id).put("repeat", repeat).put("title", title)
                    .put("note", note).put("sound", sound).put("time", time)
                    .put("enabled", enabled).put("loud", loud).put("anchorDay", anchorDay);
        }

        static Reminder from(JSONObject o) {
            Reminder r = new Reminder();
            r.id = o.optInt("id", -1);
            r.repeat = o.optInt("repeat", 0);
            r.title = o.optString("title", "");
            r.note = o.optString("note", "");
            r.sound = o.optString("sound", "marimba");
            r.time = o.optLong("time", 0);
            r.enabled = o.optBoolean("enabled", true);
            r.loud = o.optBoolean("loud", false);
            r.anchorDay = o.optInt("anchorDay", 0);
            return r;
        }
    }

    private static SharedPreferences p(Context c) {
        Context dp = c.getApplicationContext() != null ? c.getApplicationContext() : c;
        // Android 7+: spremnik dostupan i prije prvog otključavanja nakon paljenja
        if (android.os.Build.VERSION.SDK_INT >= 24) dp = dp.createDeviceProtectedStorageContext();
        return dp.getSharedPreferences("budilica", Context.MODE_PRIVATE);
    }

    // ---------------- alarmi ----------------

    static synchronized List<Alarm> alarms(Context c) {
        List<Alarm> out = new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(p(c).getString("alarms", "[]"));
            for (int i = 0; i < arr.length(); i++) out.add(Alarm.from(arr.getJSONObject(i)));
        } catch (JSONException ignored) {
        }
        return out;
    }

    static synchronized void saveAlarms(Context c, List<Alarm> list) {
        JSONArray arr = new JSONArray();
        try {
            for (Alarm a : list) arr.put(a.toJson());
        } catch (JSONException ignored) {
        }
        p(c).edit().putString("alarms", arr.toString()).commit();
    }

    static synchronized Alarm alarm(Context c, int id) {
        for (Alarm a : alarms(c)) if (a.id == id) return a;
        return null;
    }

    static synchronized void saveAlarm(Context c, Alarm a) {
        List<Alarm> list = alarms(c);
        boolean found = false;
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).id == a.id) {
                list.set(i, a);
                found = true;
            }
        }
        if (!found) list.add(a);
        saveAlarms(c, list);
    }

    static synchronized void deleteAlarm(Context c, int id) {
        List<Alarm> list = alarms(c);
        for (int i = list.size() - 1; i >= 0; i--) if (list.get(i).id == id) list.remove(i);
        saveAlarms(c, list);
        removeFromQueue(c, "A:" + id);
    }

    // ---------------- podsjetnici ----------------

    static synchronized List<Reminder> reminders(Context c) {
        List<Reminder> out = new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(p(c).getString("reminders", "[]"));
            for (int i = 0; i < arr.length(); i++) out.add(Reminder.from(arr.getJSONObject(i)));
        } catch (JSONException ignored) {
        }
        return out;
    }

    static synchronized void saveReminders(Context c, List<Reminder> list) {
        JSONArray arr = new JSONArray();
        try {
            for (Reminder r : list) arr.put(r.toJson());
        } catch (JSONException ignored) {
        }
        p(c).edit().putString("reminders", arr.toString()).commit();
    }

    static synchronized Reminder reminder(Context c, int id) {
        for (Reminder r : reminders(c)) if (r.id == id) return r;
        return null;
    }

    static synchronized void saveReminder(Context c, Reminder r) {
        List<Reminder> list = reminders(c);
        boolean found = false;
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).id == r.id) {
                list.set(i, r);
                found = true;
            }
        }
        if (!found) list.add(r);
        saveReminders(c, list);
    }

    static synchronized void deleteReminder(Context c, int id) {
        List<Reminder> list = reminders(c);
        for (int i = list.size() - 1; i >= 0; i--) if (list.get(i).id == id) list.remove(i);
        saveReminders(c, list);
        removeFromQueue(c, "R:" + id);
    }

    static synchronized int newId(Context c) {
        int id = p(c).getInt("nextId", 1);
        if (id > 300000) id = 1;
        p(c).edit().putInt("nextId", id + 1).commit();
        return id;
    }

    // ---------------- stanje zvonjave ----------------

    static synchronized String getRinging(Context c) {
        return p(c).getString("ringing", null);
    }

    /** Mijenja alarm koji zvoni; kad počne zvoniti novi, pamti se trenutak početka (za istek). */
    static synchronized void setRinging(Context c, String key) {
        if (key == null) {
            p(c).edit().remove("ringing").remove("ringStart").commit();
        } else if (!key.equals(getRinging(c))) {
            p(c).edit().putString("ringing", key).putLong("ringStart", System.currentTimeMillis()).commit();
        }
    }

    /** Kad je trenutni alarm počeo zvoniti (preživi i ponovno paljenje mobitela). */
    static synchronized long getRingStart(Context c) {
        return p(c).getLong("ringStart", 0);
    }

    static synchronized void setRingStart(Context c, long t) {
        p(c).edit().putLong("ringStart", t).commit();
    }

    static synchronized List<String> queue(Context c) {
        List<String> out = new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(p(c).getString("queue", "[]"));
            for (int i = 0; i < arr.length(); i++) out.add(arr.getString(i));
        } catch (JSONException ignored) {
        }
        return out;
    }

    private static void saveQueue(Context c, List<String> q) {
        JSONArray arr = new JSONArray();
        for (String s : q) arr.put(s);
        p(c).edit().putString("queue", arr.toString()).commit();
    }

    static synchronized void enqueue(Context c, String key) {
        if (key == null || key.equals(getRinging(c))) return;
        List<String> q = queue(c);
        if (q.contains(key)) return;
        q.add(key);
        saveQueue(c, q);
    }

    static synchronized String pollQueue(Context c) {
        List<String> q = queue(c);
        if (q.isEmpty()) return null;
        String k = q.remove(0);
        saveQueue(c, q);
        return k;
    }

    static synchronized void removeFromQueue(Context c, String key) {
        List<String> q = queue(c);
        if (q.remove(key)) saveQueue(c, q);
    }

    static synchronized int getSavedVolume(Context c) {
        return p(c).getInt("savedVol", -1);
    }

    static synchronized void setSavedVolume(Context c, int v) {
        p(c).edit().putInt("savedVol", v).commit();
    }

    /** Do kada su alarmi pauzirani ("danas više ne zvoni"); 0 = nisu. */
    static synchronized long getPauseUntil(Context c) {
        return p(c).getLong("pauseUntil", 0);
    }

    static synchronized void setPauseUntil(Context c, long t) {
        if (t <= 0) p(c).edit().remove("pauseUntil").commit();
        else p(c).edit().putLong("pauseUntil", t).commit();
    }

    /** Jezik aplikacije; engleski dok ga korisnik ne promijeni. */
    static synchronized String getLang(Context c) {
        return p(c).getString("lang", "en");
    }

    static synchronized void setLang(Context c, String lang) {
        p(c).edit().putString("lang", lang).commit();
    }

    static synchronized boolean getFlag(Context c, String name) {
        return p(c).getBoolean(name, false);
    }

    static synchronized void setFlag(Context c, String name, boolean v) {
        p(c).edit().putBoolean(name, v).commit();
    }
}
