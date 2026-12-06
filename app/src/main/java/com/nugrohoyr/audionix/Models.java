package com.nugrohoyr.audionix;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Model data ringan untuk respons API Audionix. */
public final class Models {
    private Models() {}

    public static final class Track {
        public final String videoId;
        public final String title;
        public final String artist;
        public final String thumbnail;
        public final int durationSec;

        public Track(String videoId, String title, String artist, String thumbnail, int durationSec) {
            this.videoId = videoId == null ? "" : videoId;
            this.title = title == null ? "" : title;
            this.artist = artist == null ? "" : artist;
            this.thumbnail = thumbnail == null ? "" : thumbnail;
            this.durationSec = durationSec;
        }

        public static Track fromJson(JSONObject o) {
            return new Track(
                    o.optString("videoId", ""),
                    o.optString("title", ""),
                    o.optString("artist", ""),
                    o.optString("thumbnail", ""),
                    o.optInt("duration", 0));
        }

        public JSONObject toJson() throws JSONException {
            JSONObject o = new JSONObject();
            o.put("videoId", videoId);
            o.put("title", title);
            o.put("artist", artist);
            o.put("thumbnail", thumbnail);
            o.put("duration", durationSec);
            return o;
        }
    }

    /** Satu elemen daftar: lagu, album, playlist, atau artis. */
    public static final class Item {
        public final String kind; // TRACK, ALBUM, PLAYLIST, ARTIST
        public final String id;
        public final String title;
        public final String subtitle;
        public final String thumbnail;
        public final Track track; // hanya untuk TRACK

        public Item(String kind, String id, String title, String subtitle, String thumbnail, Track track) {
            this.kind = kind;
            this.id = id;
            this.title = title;
            this.subtitle = subtitle;
            this.thumbnail = thumbnail;
            this.track = track;
        }

        public static Item ofTrack(Track t) {
            return new Item("TRACK", t.videoId, t.title, t.artist, t.thumbnail, t);
        }

        public static Item fromJson(JSONObject o) {
            String kind = o.optString("kind", "TRACK");
            switch (kind) {
                case "ALBUM":
                    return new Item("ALBUM", o.optString("albumId"), o.optString("title"),
                            o.optString("artist"), o.optString("thumbnail"), null);
                case "PLAYLIST":
                    return new Item("PLAYLIST", o.optString("playlistId"), o.optString("title"),
                            o.optString("artist"), o.optString("thumbnail"), null);
                case "ARTIST":
                    return new Item("ARTIST", o.optString("artistId"), o.optString("name"),
                            "Artis", o.optString("thumbnail"), null);
                default:
                    Track t = Track.fromJson(o);
                    return t.videoId.isEmpty() ? null : ofTrack(t);
            }
        }

        public static List<Item> listFrom(JSONArray arr) {
            List<Item> out = new ArrayList<>();
            if (arr == null) return out;
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                Item it = fromJson(o);
                if (it != null && !it.id.isEmpty()) out.add(it);
            }
            return out;
        }
    }

    public static final class Playlist {
        public final String id;
        public String name;
        public String tag; // contoh "#armada", boleh kosong
        public final List<Track> tracks;
        public long updated;

        public Playlist(String id, String name, String tag, List<Track> tracks, long updated) {
            this.id = id;
            this.name = name;
            this.tag = tag == null ? "" : tag;
            this.tracks = tracks;
            this.updated = updated;
        }
    }

    public static final class Shelf {
        public final String id;
        public final String title;
        public final List<Item> items;

        public Shelf(String id, String title, List<Item> items) {
            this.id = id;
            this.title = title;
            this.items = items;
        }
    }

    public static final class Detail {
        public final String title;
        public final String subtitle;
        public final String thumbnail;
        public final List<Track> tracks;

        public Detail(String title, String subtitle, String thumbnail, List<Track> tracks) {
            this.title = title;
            this.subtitle = subtitle;
            this.thumbnail = thumbnail;
            this.tracks = tracks;
        }
    }

    public static final class Lyrics {
        public final boolean synced;
        public final long[] timesMs;
        public final String[] lines;
        public final String plain;

        public Lyrics(boolean synced, long[] timesMs, String[] lines, String plain) {
            this.synced = synced;
            this.timesMs = timesMs;
            this.lines = lines;
            this.plain = plain;
        }

        public boolean isEmpty() {
            return (lines == null || lines.length == 0) && (plain == null || plain.isEmpty());
        }
    }
}
