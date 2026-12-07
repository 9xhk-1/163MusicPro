package com.qinghe.music163pro.util;

import android.content.Context;
import android.os.Environment;

import com.qinghe.music163pro.model.Song;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * 每日推荐的本地历史（2026-12-07）。
 *
 * <p>每次成功加载当天日推后按日期存一份快照，用户可以从「每日推荐 · ☰ → 浏览历史日推」
 * 回看以前的推荐。网易没有公开的历史日推接口（官方是本地记录），所以完全本地实现：
 * 放在公共外部存储 {@code /sdcard/163Music/daily_history/}，与 Cookie 备份同目录树，
 * 卸载应用后仍在（符合项目持久化约定）。只存必要字段，单日约几 KB。</p>
 */
public final class DailyRecommendHistory {

    private static final String DIR_NAME = "163Music";
    private static final String SUB_DIR = "daily_history";
    /** 最多保留天数（2026-12-07 需求方：只留近 10 条）。 */
    private static final int MAX_DAYS = 10;
    private static final SimpleDateFormat DATE_FMT =
            new SimpleDateFormat("yyyy-MM-dd", Locale.CHINA);

    private DailyRecommendHistory() {
    }

    private static File dir() {
        return new File(new File(Environment.getExternalStorageDirectory(), DIR_NAME), SUB_DIR);
    }

    private static File fileFor(String date) {
        return new File(dir(), date + ".json");
    }

    /** 保存某一天的日推快照（同日覆盖）。返回是否成功。 */
    public static boolean save(String date, List<Song> songs) {
        if (date == null || songs == null) {
            return false;
        }
        File dir = dir();
        if (!dir.isDirectory() && !dir.mkdirs()) {
            return false;
        }
        FileOutputStream out = null;
        try {
            JSONArray arr = new JSONArray();
            for (Song s : songs) {
                JSONObject o = new JSONObject();
                o.put("id", s.getId());
                o.put("name", s.getName());
                o.put("artist", s.getArtist());
                o.put("album", s.getAlbum());
                o.put("coverUrl", s.getCoverUrl());
                o.put("fee", s.getFee());
                arr.put(o);
            }
            JSONObject root = new JSONObject();
            root.put("date", date);
            root.put("songs", arr);
            out = new FileOutputStream(fileFor(date));
            out.write(root.toString().getBytes("UTF-8"));
            out.flush();
            pruneOld();
            return true;
        } catch (Exception e) {
            MusicLog.w("DailyRecommendHistory", "保存失败: " + e.getMessage());
            return false;
        } finally {
            if (out != null) {
                try {
                    out.close();
                } catch (Exception ignored) {
                }
            }
        }
    }

    /** 读取某一天的日推；文件不存在或损坏返回空列表。 */
    public static List<Song> load(String date) {
        List<Song> result = new ArrayList<>();
        if (date == null) {
            return result;
        }
        File file = fileFor(date);
        if (!file.exists()) {
            return result;
        }
        FileInputStream in = null;
        try {
            byte[] buf = new byte[(int) file.length()];
            in = new FileInputStream(file);
            int n = in.read(buf);
            if (n <= 0) {
                return result;
            }
            JSONObject root = new JSONObject(new String(buf, 0, n, "UTF-8"));
            JSONArray arr = root.optJSONArray("songs");
            if (arr == null) {
                return result;
            }
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) {
                    continue;
                }
                Song s = new Song();
                s.setId(o.optLong("id"));
                s.setName(o.optString("name"));
                s.setArtist(o.optString("artist"));
                s.setAlbum(o.optString("album"));
                s.setCoverUrl(o.optString("coverUrl"));
                s.setFee(o.optInt("fee"));
                result.add(s);
            }
        } catch (Exception e) {
            MusicLog.w("DailyRecommendHistory", "读取失败: " + e.getMessage());
        } finally {
            if (in != null) {
                try {
                    in.close();
                } catch (Exception ignored) {
                }
            }
        }
        return result;
    }

    /** 已有历史的日期列表，按日期倒序（最近在前）。 */
    public static List<String> listDates() {
        List<String> dates = new ArrayList<>();
        File dir = dir();
        File[] files = dir.listFiles();
        if (files == null) {
            return dates;
        }
        for (File f : files) {
            String name = f.getName();
            if (name.endsWith(".json")) {
                dates.add(name.substring(0, name.length() - 5));
            }
        }
        Collections.sort(dates, new Comparator<String>() {
            @Override
            public int compare(String a, String b) {
                return b.compareTo(a); // 倒序
            }
        });
        return dates;
    }

    /** 今天的日期串（yyyy-MM-dd）。 */
    public static String today() {
        return DATE_FMT.format(new Date());
    }

    /** 清理超过 MAX_DAYS 的旧文件。 */
    private static void pruneOld() {
        List<String> dates = listDates();
        for (int i = MAX_DAYS; i < dates.size(); i++) {
            File f = fileFor(dates.get(i));
            if (f.exists()) {
                f.delete();
            }
        }
    }
}
