package com.gizlikale.oyun;

import com.gizlikale.oyun.GameModels.Player;
import com.gizlikale.oyun.GameModels.PlayerAction;
import com.gizlikale.oyun.GameModels.RevealBid;
import com.gizlikale.oyun.GameModels.RoomState;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Gizli Kale Kusatmasi - %0 sans, %100 saf strateji ve kart sayma oyun motoru.
 * 2-8 oyuncu (4-7 ideal!), herkeste ayni 12 savasci karti (1-12).
 */
public class GameEngine {

    public static final int TOTAL_ROUNDS = 12;

    // 9 Altin Kale + 3 Lanetli Kule = 12 dengeli hedef
    private static final int[] TARGET_VALUES = new int[]{
            200, 300, 400, 500, 600, 700, 800, 900, 1000, -200, -300, -400
    };

    public static RoomState createLobby(String hostId) {
        RoomState s = new RoomState();
        s.hostId = hostId;
        s.phase = "LOBBY";
        s.step = 1;
        s.headline = "Şövalyeler Lobiye Katılıyor...";
        s.subline = "Herkes bağlandığında Oda Kurucu kuşatmayı başlatabilir!";
        return s;
    }

    public static void startNewGame(RoomState state, Map<String, Player> lobbyPlayers) {
        state.players.clear();
        for (Player src : lobbyPlayers.values()) {
            Player p = new Player();
            p.id = src.id;
            p.name = src.name;
            p.avatar = src.avatar;
            p.joinedAt = src.joinedAt;
            p.gold = 500; // Baslangic hazinesi (eksiye dusme moral bozuklugunu onler!)
            p.castlesWon = 0;
            p.clashCount = 0;
            p.cursesTaken = 0;
            p.bestStealCard = 99;
            p.remainingCards.clear();
            for (int c = 1; c <= 12; c++) p.remainingCards.add(c);
            state.players.put(p.id, p);
        }

        state.targetDeck.clear();
        for (int v : TARGET_VALUES) state.targetDeck.add(v);
        Collections.shuffle(state.targetDeck);

        state.round = 0;
        state.carryOver = 0;
        state.lastBids.clear();
        startNextRound(state);
    }

    public static void startNextRound(RoomState state) {
        state.round += 1;
        if (state.round > TOTAL_ROUNDS || state.targetDeck.isEmpty()) {
            state.phase = "GAME_OVER";
            state.step += 1;
            state.headline = "\uD83C\uDFC6 KUŞATMA TAMAMLANDI! KRALLIK PODYUMU!";
            state.subline = "12 turun tamamı oynandı!";
            return;
        }

        state.currentTarget = state.targetDeck.remove(0);
        state.totalPot = state.currentTarget + state.carryOver;
        if (state.totalPot == 0) {
            // Devreden lanet ve kale birbirini sifirlarsa kucuk bir bonus kale olsun
            state.totalPot = 300;
        }
        state.lastBids.clear();
        state.lastResultType = "";
        state.phase = "BIDDING";
        state.step += 1;

        String rolloverNote = (state.carryOver != 0)
                ? " (Önceki turdan devreden " + (state.carryOver > 0 ? "+" : "") + state.carryOver + " dahil!)"
                : "";

        if (state.totalPot > 0) {
            state.headline = "\uD83C\uDFF0 ALTIN KALE: +" + state.totalPot + " ALTIN!";
            state.subline = "En yüksek EŞSİZ kartı atan kaleyi alır! Aynı kartlar çarpışır!" + rolloverNote;
        } else {
            state.headline = "\uD83D\uDC7B LANETLİ KULE: " + state.totalPot + " ALTIN!";
            state.subline = "Ters kural! En DÜŞÜK eşsiz kartı atan altın kaybeder!" + rolloverNote;
        }
    }

    public static boolean allBidsReady(RoomState state, Map<String, PlayerAction> actions) {
        if (state.players.isEmpty()) return false;
        for (Player p : state.players.values()) {
            PlayerAction a = actions.get(p.id);
            if (a == null || a.step != state.step || a.cardNum < 1 || a.cardNum > 12) {
                return false;
            }
        }
        return true;
    }

    public static void resolveBids(RoomState state, Map<String, PlayerAction> actions) {
        List<Player> ordered = state.getOrderedPlayers();
        Map<String, Integer> chosen = new HashMap<>();
        Map<Integer, Integer> freq = new HashMap<>();

        for (Player p : ordered) {
            PlayerAction a = actions.get(p.id);
            int card;
            if (a != null && a.step == state.step && p.remainingCards.contains(a.cardNum)) {
                card = a.cardNum;
            } else if (!p.remainingCards.isEmpty()) {
                // Zorla ilerletme durumunda eldeki en kucuk kart otomatik oynanir
                card = p.remainingCards.get(0);
            } else {
                card = 1;
            }
            chosen.put(p.id, card);
            Integer c = freq.get(card);
            freq.put(card, (c == null ? 0 : c) + 1);
        }

        // Kullanilan kartlari ellerden dus
        for (Player p : ordered) {
            Integer played = chosen.get(p.id);
            if (played != null) {
                p.remainingCards.remove(played);
            }
        }

        // Benzersiz (carpismayan) kartlari bul
        Player winner = null;
        int bestCard = (state.totalPot > 0) ? -1 : 999;
        int clashPlayers = 0;

        for (Player p : ordered) {
            int card = chosen.get(p.id);
            int count = freq.get(card);
            if (count >= 2) {
                p.clashCount++;
                clashPlayers++;
            } else {
                if (state.totalPot > 0) {
                    if (card > bestCard) {
                        bestCard = card;
                        winner = p;
                    }
                } else {
                    if (card < bestCard) {
                        bestCard = card;
                        winner = p;
                    }
                }
            }
        }

        // Acilis kartlarini kaydet (buyukten kucuge sirali gosterim)
        state.lastBids.clear();
        for (Player p : ordered) {
            int card = chosen.get(p.id);
            int count = freq.get(card);
            RevealBid rb = new RevealBid();
            rb.playerId = p.id;
            rb.playerName = p.name;
            rb.playerAvatar = p.avatar;
            rb.cardNum = card;
            if (count >= 2) {
                rb.status = "CLASH";
            } else if (winner != null && p.id.equals(winner.id)) {
                rb.status = (state.totalPot > 0) ? "WIN" : "CURSE";
            } else {
                rb.status = "SAFE";
            }
            state.lastBids.add(rb);
        }

        Collections.sort(state.lastBids, new Comparator<RevealBid>() {
            @Override
            public int compare(RevealBid a, RevealBid b) {
                return Integer.compare(b.cardNum, a.cardNum);
            }
        });

        // Sonucu uygula
        if (winner == null) {
            // HERKES CARPISTI! Hazine bir sonraki tura devreder!
            state.carryOver = state.totalPot;
            state.lastResultType = "ROLLOVER";
            state.headline = "\uD83D\uDCA5 HERKES ÇARPIŞTI! KİMSE ALAMADI!";
            if (state.round < TOTAL_ROUNDS) {
                state.subline = (state.totalPot > 0 ? "+" : "") + state.totalPot
                        + " Altın bir sonraki turun üstüne EKLENDİ!";
            } else {
                state.subline = "Son turda herkes birbirini patlattı!";
            }
        } else if (state.totalPot > 0) {
            winner.gold += state.totalPot;
            winner.castlesWon++;
            if (bestCard < winner.bestStealCard) winner.bestStealCard = bestCard;
            state.carryOver = 0;
            state.lastResultType = (clashPlayers > 0) ? "CLASH_WIN" : "WIN";
            state.headline = "\uD83D\uDC51 " + winner.avatar + " " + winner.name
                    + " (" + bestCard + " " + GameModels.warriorEmoji(bestCard) + ") KALEYİ KAPTI!";
            state.subline = "+" + state.totalPot + " Altın kazandı!"
                    + (clashPlayers > 0 ? " (" + clashPlayers + " oyuncu çarpışıp iptal oldu! \u26A1)" : "");
        } else {
            winner.gold = Math.max(0, winner.gold + state.totalPot);
            winner.cursesTaken++;
            state.carryOver = 0;
            state.lastResultType = "CURSE";
            state.headline = "\uD83D\uDC7B " + winner.avatar + " " + winner.name
                    + " (" + bestCard + " " + GameModels.warriorEmoji(bestCard) + ") LANETE YAKALANDI!";
            state.subline = state.totalPot + " Altın kaybetti!"
                    + (clashPlayers > 0 ? " (Çarpışanlar kıl payı kurtuldu!)" : "");
        }

        state.phase = "REVEAL";
        state.step += 1;
    }

    public static List<Player> getLeaderboard(RoomState state) {
        List<Player> list = new ArrayList<>(state.players.values());
        Collections.sort(list, new Comparator<Player>() {
            @Override
            public int compare(Player a, Player b) {
                int c = Integer.compare(b.gold, a.gold);
                if (c != 0) return c;
                return Integer.compare(b.castlesWon, a.castlesWon);
            }
        });
        return list;
    }

    public static String getFunBadge(Player target, List<Player> ranked) {
        if (ranked.isEmpty()) return "\uD83C\uDF1F Cesur Şövalye";
        if (target.id.equals(ranked.get(0).id)) return "\uD83D\uDC51 Krallık Hükümdarı";

        Player topCastles = ranked.get(0);
        Player topClash = ranked.get(0);
        Player topCurse = ranked.get(0);
        Player topSteal = ranked.get(0);

        for (Player p : ranked) {
            if (p.castlesWon > topCastles.castlesWon) topCastles = p;
            if (p.clashCount > topClash.clashCount) topClash = p;
            if (p.cursesTaken > topCurse.cursesTaken) topCurse = p;
            if (p.bestStealCard < topSteal.bestStealCard) topSteal = p;
        }

        if (target.bestStealCard <= 8 && target.id.equals(topSteal.id)) return "\uD83D\uDC09 Kuşatma Dahisi";
        if (target.castlesWon > 0 && target.id.equals(topCastles.id)) return "\uD83C\uDFF0 Kale Fatihi";
        if (target.clashCount > 0 && target.id.equals(topClash.id)) return "\uD83D\uDCA5 Çarpışma Kralı";
        if (target.cursesTaken > 0 && target.id.equals(topCurse.id)) return "\uD83D\uDC7B Hayalet Mıknatısı";
        return "\uD83C\uDF1F Cesur Şövalye";
    }
}
