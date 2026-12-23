package com.gizlikale.oyun;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Gizli Kale Kusatmasi veri modelleri.
 * Tum emojiler Android 5.1 Lollipop (Unicode 6.0) ile %100 uyumludur.
 */
public class GameModels {

    public static final String[] AVATARS = new String[]{
            "\uD83D\uDC31", // Kedi
            "\uD83D\uDC36", // Kopek
            "\uD83D\uDC3C", // Panda
            "\uD83D\uDC35", // Maymun
            "\uD83D\uDC38", // Kurbaga
            "\uD83D\uDC27", // Penguen
            "\uD83D\uDC2F", // Kaplan
            "\uD83D\uDC19", // Ahtapot
            "\uD83D\uDC33", // Balina
            "\uD83D\uDC7D"  // Uzayli
    };

    // 1..12 Savasci Kartlari (Unicode 6.0)
    public static String warriorEmoji(int num) {
        switch (num) {
            case 1: return "\uD83D\uDC2D";  // Fare Gozcu
            case 2: return "\uD83D\uDC22";  // Kalkanli Kaplumbaga
            case 3: return "\uD83D\uDC35";  // Okcu Maymun
            case 4: return "\uD83D\uDC36";  // Muhafiz Kopek
            case 5: return "\uD83D\uDC31";  // Ninja Kedi
            case 6: return "\uD83D\uDC3A";  // Kurt Savasci
            case 7: return "\uD83D\uDC3B";  // Ayi Sovalye
            case 8: return "\uD83D\uDC2F";  // Kaplan Komutan
            case 9: return "\u26A1";        // Yildirim Buyucu
            case 10: return "\uD83D\uDD25"; // Alev Sovalye
            case 11: return "\uD83D\uDC51"; // Kraliyet Muhafizi
            case 12: return "\uD83D\uDC09"; // Altin Ejderha
            default: return "\u2B50";
        }
    }

    public static String warriorName(int num) {
        switch (num) {
            case 1: return "Gözcü";
            case 2: return "Kalkanlı";
            case 3: return "Okçu";
            case 4: return "Muhafız";
            case 5: return "Ninja";
            case 6: return "Kurt";
            case 7: return "Şövalye";
            case 8: return "Komutan";
            case 9: return "Büyücü";
            case 10: return "Alev";
            case 11: return "Kraliyet";
            case 12: return "Ejderha";
            default: return "Kart";
        }
    }

    public static class Player {
        public String id;
        public String name;
        public String avatar;
        public long joinedAt;
        public int gold;
        public int castlesWon;
        public int clashCount;
        public int cursesTaken;
        public int bestStealCard; // En kucuk kartla aldigi kale (akilli hamle rozeti)
        public List<Integer> remainingCards = new ArrayList<>();

        public JSONObject toJson() throws JSONException {
            JSONObject obj = new JSONObject();
            obj.put("id", id);
            obj.put("name", name);
            obj.put("avatar", avatar);
            obj.put("joinedAt", joinedAt);
            obj.put("gold", gold);
            obj.put("castlesWon", castlesWon);
            obj.put("clashCount", clashCount);
            obj.put("cursesTaken", cursesTaken);
            obj.put("bestStealCard", bestStealCard);

            JSONArray arr = new JSONArray();
            for (Integer c : remainingCards) arr.put(c);
            obj.put("remainingCards", arr);
            return obj;
        }

        public static Player fromJson(String keyId, JSONObject obj) {
            Player p = new Player();
            p.id = obj.optString("id", keyId);
            p.name = obj.optString("name", "Şövalye");
            p.avatar = obj.optString("avatar", AVATARS[0]);
            p.joinedAt = obj.optLong("joinedAt", 0);
            p.gold = obj.optInt("gold", 500);
            p.castlesWon = obj.optInt("castlesWon", 0);
            p.clashCount = obj.optInt("clashCount", 0);
            p.cursesTaken = obj.optInt("cursesTaken", 0);
            p.bestStealCard = obj.optInt("bestStealCard", 99);

            JSONArray arr = obj.optJSONArray("remainingCards");
            if (arr != null) {
                for (int i = 0; i < arr.length(); i++) {
                    p.remainingCards.add(arr.optInt(i, 1));
                }
            }
            return p;
        }
    }

    public static class RevealBid {
        public String playerId;
        public String playerName;
        public String playerAvatar;
        public int cardNum;
        public String status; // WIN, CLASH, CURSE, SAFE

        public JSONObject toJson() throws JSONException {
            JSONObject o = new JSONObject();
            o.put("playerId", playerId);
            o.put("playerName", playerName);
            o.put("playerAvatar", playerAvatar);
            o.put("cardNum", cardNum);
            o.put("status", status);
            return o;
        }

        public static RevealBid fromJson(JSONObject o) {
            RevealBid b = new RevealBid();
            b.playerId = o.optString("playerId", "");
            b.playerName = o.optString("playerName", "");
            b.playerAvatar = o.optString("playerAvatar", AVATARS[0]);
            b.cardNum = o.optInt("cardNum", 1);
            b.status = o.optString("status", "SAFE");
            return b;
        }
    }

    public static class PlayerAction {
        public int step;
        public int cardNum;

        public JSONObject toJson() throws JSONException {
            JSONObject o = new JSONObject();
            o.put("step", step);
            o.put("cardNum", cardNum);
            return o;
        }

        public static PlayerAction fromJson(JSONObject o) {
            if (o == null) return null;
            PlayerAction a = new PlayerAction();
            a.step = o.optInt("step", 0);
            a.cardNum = o.optInt("cardNum", 0);
            return a;
        }
    }

    public static class Reaction {
        public long ts;
        public String senderName;
        public String senderAvatar;
        public String emoji;
        public String text;

        public JSONObject toJson() throws JSONException {
            JSONObject o = new JSONObject();
            o.put("ts", ts);
            o.put("senderName", senderName != null ? senderName : "");
            o.put("senderAvatar", senderAvatar != null ? senderAvatar : "");
            o.put("emoji", emoji != null ? emoji : "");
            o.put("text", text != null ? text : "");
            return o;
        }

        public static Reaction fromJson(JSONObject o) {
            if (o == null) return null;
            Reaction r = new Reaction();
            r.ts = o.optLong("ts", 0);
            r.senderName = o.optString("senderName", "");
            r.senderAvatar = o.optString("senderAvatar", "");
            r.emoji = o.optString("emoji", "");
            r.text = o.optString("text", "");
            return r;
        }
    }

    public static class RoomState {
        public String hostId = "";
        public String phase = "LOBBY"; // LOBBY, BIDDING, REVEAL, GAME_OVER
        public int round = 0;          // 1..12
        public int step = 1;
        public int currentTarget = 0;  // Bu turun hedefi (+200..+1000 veya -200..-400)
        public int carryOver = 0;      // Onceki turdan devreden hazine
        public int totalPot = 0;       // currentTarget + carryOver
        public String lastResultType = ""; // WIN, CLASH_WIN, CURSE, ROLLOVER
        public String headline = "";
        public String subline = "";
        public List<Integer> targetDeck = new ArrayList<>();
        public List<RevealBid> lastBids = new ArrayList<>();
        public Map<String, Player> players = new LinkedHashMap<>();

        public List<Player> getOrderedPlayers() {
            List<Player> list = new ArrayList<>(players.values());
            Collections.sort(list, new Comparator<Player>() {
                @Override
                public int compare(Player a, Player b) {
                    int cmp = Long.compare(a.joinedAt, b.joinedAt);
                    return cmp != 0 ? cmp : a.id.compareTo(b.id);
                }
            });
            return list;
        }

        public JSONObject toJson() throws JSONException {
            JSONObject o = new JSONObject();
            o.put("hostId", hostId);
            o.put("phase", phase);
            o.put("round", round);
            o.put("step", step);
            o.put("currentTarget", currentTarget);
            o.put("carryOver", carryOver);
            o.put("totalPot", totalPot);
            o.put("lastResultType", lastResultType);
            o.put("headline", headline);
            o.put("subline", subline);

            JSONArray td = new JSONArray();
            for (Integer t : targetDeck) td.put(t);
            o.put("targetDeck", td);

            JSONArray lb = new JSONArray();
            for (RevealBid b : lastBids) lb.put(b.toJson());
            o.put("lastBids", lb);

            JSONObject pObj = new JSONObject();
            for (Map.Entry<String, Player> e : players.entrySet()) {
                pObj.put(e.getKey(), e.getValue().toJson());
            }
            o.put("players", pObj);
            return o;
        }

        public static RoomState fromJson(JSONObject o) {
            RoomState s = new RoomState();
            if (o == null) return s;
            s.hostId = o.optString("hostId", "");
            s.phase = o.optString("phase", "LOBBY");
            s.round = o.optInt("round", 0);
            s.step = o.optInt("step", 1);
            s.currentTarget = o.optInt("currentTarget", 0);
            s.carryOver = o.optInt("carryOver", 0);
            s.totalPot = o.optInt("totalPot", 0);
            s.lastResultType = o.optString("lastResultType", "");
            s.headline = o.optString("headline", "");
            s.subline = o.optString("subline", "");

            JSONArray td = o.optJSONArray("targetDeck");
            if (td != null) {
                for (int i = 0; i < td.length(); i++) s.targetDeck.add(td.optInt(i, 500));
            }
            JSONArray lb = o.optJSONArray("lastBids");
            if (lb != null) {
                for (int i = 0; i < lb.length(); i++) {
                    JSONObject bo = lb.optJSONObject(i);
                    if (bo != null) s.lastBids.add(RevealBid.fromJson(bo));
                }
            }
            JSONObject pObj = o.optJSONObject("players");
            if (pObj != null) {
                Iterator<String> keys = pObj.keys();
                while (keys.hasNext()) {
                    String k = keys.next();
                    JSONObject item = pObj.optJSONObject(k);
                    if (item != null) s.players.put(k, Player.fromJson(k, item));
                }
            }
            return s;
        }
    }

    public static class RoomSnapshot {
        public RoomState state;
        public Map<String, Player> lobbyPlayers = new LinkedHashMap<>();
        public Map<String, PlayerAction> actions = new LinkedHashMap<>();
        public Reaction latestReaction = null;

        public static RoomSnapshot fromJson(JSONObject root) {
            RoomSnapshot snap = new RoomSnapshot();
            if (root == null) return snap;

            JSONObject st = root.optJSONObject("state");
            if (st != null) snap.state = RoomState.fromJson(st);

            JSONObject lp = root.optJSONObject("lobbyPlayers");
            if (lp != null) {
                Iterator<String> keys = lp.keys();
                while (keys.hasNext()) {
                    String k = keys.next();
                    JSONObject item = lp.optJSONObject(k);
                    if (item != null) snap.lobbyPlayers.put(k, Player.fromJson(k, item));
                }
            }

            JSONObject act = root.optJSONObject("actions");
            if (act != null) {
                Iterator<String> keys = act.keys();
                while (keys.hasNext()) {
                    String k = keys.next();
                    JSONObject item = act.optJSONObject(k);
                    if (item != null) snap.actions.put(k, PlayerAction.fromJson(item));
                }
            }

            JSONObject r = root.optJSONObject("reaction");
            if (r != null) snap.latestReaction = Reaction.fromJson(r);
            return snap;
        }
    }
}
