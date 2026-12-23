package com.gizlikale.oyun;

import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.view.animation.OvershootInterpolator;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.gizlikale.oyun.GameModels.Player;
import com.gizlikale.oyun.GameModels.PlayerAction;
import com.gizlikale.oyun.GameModels.Reaction;
import com.gizlikale.oyun.GameModels.RevealBid;
import com.gizlikale.oyun.GameModels.RoomSnapshot;
import com.gizlikale.oyun.GameModels.RoomState;

import org.json.JSONObject;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

/**
 * Gizli Kale Kusatmasi - Ana Aktivite.
 * %0 sans, %100 saf strateji (4-7 oyuncu, 2-8 dinamik), ozel "Nasil Oynanir?" sayfasi,
 * carpisan kart animasyonlari ve epik ses/muzik deneyimi.
 */
public class MainActivity extends AppCompatActivity {

    private static final long POLL_INTERVAL_MS = 850;

    // Paneller
    private View rootContainer, panelHome, panelHowToPlay, panelLobby, panelGame, panelGameOver;
    private String activeBasePanel = "HOME";
    private boolean showingHowToPlay = false;

    // Giris
    private EditText etPlayerName, etRoomCode;
    private TextView tvHomeStatus;
    private LinearLayout layoutAvatarsRow1, layoutAvatarsRow2;
    private Button btnMusicHome, btnMuteHome, btnMusicGame, btnMuteGame;
    private final Button[] avatarButtons = new Button[GameModels.AVATARS.length];
    private int selectedAvatarIndex = 0;

    // Lobi
    private TextView tvLobbyCode, tvLobbyCount, tvLobbyWaiting;
    private LinearLayout layoutLobbyPlayers;
    private Button btnStartGame;

    // Oyun
    private TextView tvRoundTitle, tvMyGold, tvReactionBanner, tvHeadline, tvSubline, tvBidStatus, tvWaitNextRound;
    private LinearLayout targetCardBox, layoutPlayersList, panelBiddingHand, layoutCardsRow1, layoutCardsRow2;
    private LinearLayout panelRevealArea, layoutRevealCards;
    private SiegeTargetView siegeTargetView;
    private Button btnHostForce, btnNextRound;
    private final Button[] warriorButtons = new Button[12]; // 1..12

    // Podyum & Efektler
    private LinearLayout layoutPodiumList;
    private Button btnPlayAgain;
    private SiegeFxOverlayView fxOverlay;

    // Ag & Durum
    private FirebaseClient firebase;
    private EpicAudioEngine audio;
    private final Handler pollHandler = new Handler(Looper.getMainLooper());

    private String myPlayerId;
    private String currentRoomCode = null;
    private boolean isHost = false;
    private boolean pollingActive = false;
    private boolean pollInFlight = false;
    private boolean hostWriteInFlight = false;

    private RoomSnapshot latestSnapshot = null;
    private int lastSentBidStep = -1;
    private int lastSentCardNum = 0;
    private int lastEffectStep = -1;
    private int lastRevealAnimStep = -1;
    private long lastReactionTs = 0;
    private long lastReactionShownAt = 0;

    private final Runnable pollRunnable = new Runnable() {
        @Override
        public void run() {
            if (!pollingActive || currentRoomCode == null) return;
            fetchRoomSnapshot();
            pollHandler.postDelayed(this, POLL_INTERVAL_MS);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        setContentView(R.layout.activity_main);

        myPlayerId = FirebaseConfig.getOrCreatePlayerId(this);
        firebase = new FirebaseClient(FirebaseConfig.getBaseUrl(this));
        audio = new EpicAudioEngine();

        bindViews();
        setupAvatarPicker();
        setupWarriorHandButtons();
        setupListeners();

        etPlayerName.setText(FirebaseConfig.getSavedName(this));
        selectAvatar(FirebaseConfig.getSavedAvatarIndex(this));
        showBasePanel("HOME");
    }

    private void bindViews() {
        rootContainer = findViewById(R.id.rootContainer);
        panelHome = findViewById(R.id.panelHome);
        panelHowToPlay = findViewById(R.id.panelHowToPlay);
        panelLobby = findViewById(R.id.panelLobby);
        panelGame = findViewById(R.id.panelGame);
        panelGameOver = findViewById(R.id.panelGameOver);

        etPlayerName = findViewById(R.id.etPlayerName);
        etRoomCode = findViewById(R.id.etRoomCode);
        tvHomeStatus = findViewById(R.id.tvHomeStatus);
        layoutAvatarsRow1 = findViewById(R.id.layoutAvatarsRow1);
        layoutAvatarsRow2 = findViewById(R.id.layoutAvatarsRow2);
        btnMusicHome = findViewById(R.id.btnMusicHome);
        btnMuteHome = findViewById(R.id.btnMuteHome);
        btnMusicGame = findViewById(R.id.btnMusicGame);
        btnMuteGame = findViewById(R.id.btnMuteGame);

        tvLobbyCode = findViewById(R.id.tvLobbyCode);
        tvLobbyCount = findViewById(R.id.tvLobbyCount);
        tvLobbyWaiting = findViewById(R.id.tvLobbyWaiting);
        layoutLobbyPlayers = findViewById(R.id.layoutLobbyPlayers);
        btnStartGame = findViewById(R.id.btnStartGame);

        tvRoundTitle = findViewById(R.id.tvRoundTitle);
        tvMyGold = findViewById(R.id.tvMyGold);
        tvReactionBanner = findViewById(R.id.tvReactionBanner);
        tvHeadline = findViewById(R.id.tvHeadline);
        tvSubline = findViewById(R.id.tvSubline);
        tvBidStatus = findViewById(R.id.tvBidStatus);
        tvWaitNextRound = findViewById(R.id.tvWaitNextRound);
        targetCardBox = findViewById(R.id.targetCardBox);
        siegeTargetView = findViewById(R.id.siegeTargetView);
        layoutPlayersList = findViewById(R.id.layoutPlayersList);
        panelBiddingHand = findViewById(R.id.panelBiddingHand);
        layoutCardsRow1 = findViewById(R.id.layoutCardsRow1);
        layoutCardsRow2 = findViewById(R.id.layoutCardsRow2);
        panelRevealArea = findViewById(R.id.panelRevealArea);
        layoutRevealCards = findViewById(R.id.layoutRevealCards);
        btnHostForce = findViewById(R.id.btnHostForce);
        btnNextRound = findViewById(R.id.btnNextRound);

        layoutPodiumList = findViewById(R.id.layoutPodiumList);
        btnPlayAgain = findViewById(R.id.btnPlayAgain);
        fxOverlay = findViewById(R.id.fxOverlay);
    }

    private void setupAvatarPicker() {
        layoutAvatarsRow1.removeAllViews();
        layoutAvatarsRow2.removeAllViews();
        for (int i = 0; i < GameModels.AVATARS.length; i++) {
            final int idx = i;
            Button b = new Button(this);
            b.setText(GameModels.AVATARS[i]);
            b.setTextSize(26f);
            b.setPadding(0, 0, 0, 0);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(56), 1f);
            lp.setMargins(dp(4), dp(2), dp(4), dp(2));
            b.setLayoutParams(lp);
            b.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { audio.playClick(); selectAvatar(idx); }
            });
            avatarButtons[i] = b;
            if (i < 5) layoutAvatarsRow1.addView(b);
            else layoutAvatarsRow2.addView(b);
        }
    }

    private void selectAvatar(int index) {
        if (index < 0 || index >= GameModels.AVATARS.length) index = 0;
        selectedAvatarIndex = index;
        FirebaseConfig.saveAvatarIndex(this, index);
        for (int i = 0; i < avatarButtons.length; i++) {
            avatarButtons[i].setBackgroundResource(
                    i == selectedAvatarIndex ? R.drawable.bg_card_gold : R.drawable.bg_pill);
        }
    }

    private void setupWarriorHandButtons() {
        layoutCardsRow1.removeAllViews();
        layoutCardsRow2.removeAllViews();
        for (int i = 0; i < 12; i++) {
            final int cardNum = i + 1;
            Button b = new Button(this);
            b.setAllCaps(false);
            b.setTextColor(Color.WHITE);
            b.setTextSize(15f);
            b.setPadding(dp(2), dp(2), dp(2), dp(2));
            b.setText(GameModels.warriorEmoji(cardNum) + "  " + cardNum + "\n" + GameModels.warriorName(cardNum));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f);
            lp.setMargins(dp(3), 0, dp(3), 0);
            b.setLayoutParams(lp);
            b.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { sendBidCard(cardNum); }
            });
            warriorButtons[i] = b;
            if (i < 6) layoutCardsRow1.addView(b);
            else layoutCardsRow2.addView(b);
        }
    }

    private void setupListeners() {
        // Nasil Oynanir ac / kapa
        View.OnClickListener openRules = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                audio.playClick();
                showingHowToPlay = true;
                updateVisiblePanels();
            }
        };
        findViewById(R.id.btnHowToPlayHome).setOnClickListener(openRules);
        findViewById(R.id.btnHowToPlayLobby).setOnClickListener(openRules);
        findViewById(R.id.btnHowToPlayGame).setOnClickListener(openRules);

        findViewById(R.id.btnCloseHowToPlay).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                audio.playClick();
                showingHowToPlay = false;
                updateVisiblePanels();
            }
        });

        // Ses & Muzik
        View.OnClickListener muteToggle = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                audio.toggleSfx();
                String ic = audio.isSfxMuted() ? "\uD83D\uDD07" : "\uD83D\uDD0A";
                btnMuteHome.setText(ic);
                btnMuteGame.setText(ic);
            }
        };
        btnMuteHome.setOnClickListener(muteToggle);
        btnMuteGame.setOnClickListener(muteToggle);

        View.OnClickListener musicToggle = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                audio.toggleMusic();
                boolean on = audio.isMusicPlaying();
                btnMusicHome.setText(on ? "\uD83C\uDFB5 Müzik: Açık" : "\uD83C\uDFB5 Müzik: Kapalı");
                btnMusicGame.setBackgroundResource(on ? R.drawable.bg_btn_green : R.drawable.bg_pill);
            }
        };
        btnMusicHome.setOnClickListener(musicToggle);
        btnMusicGame.setOnClickListener(musicToggle);

        findViewById(R.id.btnCreateRoom).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { audio.playClick(); createRoom(); }
        });
        findViewById(R.id.btnJoinRoom).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { audio.playClick(); joinRoom(); }
        });
        findViewById(R.id.btnLeaveLobby).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { audio.playClick(); leaveRoomToHome(); }
        });
        findViewById(R.id.btnLeaveGame).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { audio.playClick(); confirmLeaveGame(); }
        });
        findViewById(R.id.btnBackHome).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { audio.playClick(); leaveRoomToHome(); }
        });
        btnStartGame.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { audio.playClick(); hostStartGame(); }
        });
        btnPlayAgain.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { audio.playClick(); hostStartGame(); }
        });
        btnNextRound.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { audio.playClick(); hostAdvanceRound(); }
        });
        btnHostForce.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { audio.playClick(); hostForceAdvance(); }
        });

        // Tezahurat butonlari
        findViewById(R.id.btnCheer1).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { sendReaction("\uD83D\uDCA5", "Ne çarpışmaydı be!"); }
        });
        findViewById(R.id.btnCheer2).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { sendReaction("\uD83D\uDE02", "Ters köşe!"); }
        });
        findViewById(R.id.btnCheer3).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { sendReaction("\uD83D\uDC09", "Ejderhayı sakla!"); }
        });
        findViewById(R.id.btnCheer4).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { sendReaction("\uD83D\uDC4F", "Zekice hamle!"); }
        });
    }

    private String roomPath(String code) {
        return FirebaseConfig.ROOT_NODE + "/" + code;
    }

    private boolean validateName() {
        String name = etPlayerName.getText().toString().trim();
        if (name.isEmpty()) {
            tvHomeStatus.setText("Lütfen önce adını yaz!");
            return false;
        }
        FirebaseConfig.saveName(this, name);
        return true;
    }

    private Player buildSelfPlayer() {
        Player p = new Player();
        p.id = myPlayerId;
        p.name = etPlayerName.getText().toString().trim();
        p.avatar = GameModels.AVATARS[selectedAvatarIndex];
        p.joinedAt = System.currentTimeMillis();
        return p;
    }

    private void createRoom() {
        if (!validateName()) return;
        final String code = String.format(Locale.US, "%04d", 1000 + new Random().nextInt(9000));
        tvHomeStatus.setText("Kuşatma odası kuruluyor (" + code + ")...");

        try {
            RoomState lobby = GameEngine.createLobby(myPlayerId);
            Player hostP = buildSelfPlayer();

            JSONObject root = new JSONObject();
            root.put("state", lobby.toJson());
            JSONObject lp = new JSONObject();
            lp.put(myPlayerId, hostP.toJson());
            root.put("lobbyPlayers", lp);

            firebase.put(roomPath(code), root.toString(), new FirebaseClient.SimpleCallback() {
                @Override public void onSuccess() { enterRoom(code, true); }
                @Override public void onError(String message) { tvHomeStatus.setText("Oda kurulamadı: " + message); }
            });
        } catch (Exception e) {
            tvHomeStatus.setText("Hata: " + e.getMessage());
        }
    }

    private void joinRoom() {
        if (!validateName()) return;
        final String code = etRoomCode.getText().toString().trim();
        if (code.length() != 4) {
            tvHomeStatus.setText("Lütfen 4 haneli oda kodunu gir!");
            return;
        }
        tvHomeStatus.setText("Oda aranıyor (" + code + ")...");

        firebase.get(roomPath(code) + "/state", new FirebaseClient.DataCallback() {
            @Override
            public void onSuccess(String jsonBody) {
                if (jsonBody == null || "null".equals(jsonBody.trim())) {
                    tvHomeStatus.setText("Bu kodla bir oda bulunamadı (" + code + ")!");
                    return;
                }
                try {
                    RoomState existing = RoomState.fromJson(new JSONObject(jsonBody));
                    boolean alreadyIn = existing.players.containsKey(myPlayerId);
                    boolean inLobby = "LOBBY".equals(existing.phase);
                    if (!inLobby && !alreadyIn) {
                        tvHomeStatus.setText("Bu odada kuşatma zaten başlamış!");
                        return;
                    }
                    final boolean amHost = myPlayerId.equals(existing.hostId);
                    if (alreadyIn) {
                        enterRoom(code, amHost);
                        return;
                    }
                    Player me = buildSelfPlayer();
                    firebase.put(roomPath(code) + "/lobbyPlayers/" + myPlayerId, me.toJson().toString(),
                            new FirebaseClient.SimpleCallback() {
                                @Override public void onSuccess() { enterRoom(code, amHost); }
                                @Override public void onError(String msg) { tvHomeStatus.setText("Katılınamadı: " + msg); }
                            });
                } catch (Exception e) {
                    tvHomeStatus.setText("Oda verisi okunamadı: " + e.getMessage());
                }
            }

            @Override
            public void onError(String message) {
                tvHomeStatus.setText("Bağlantı hatası: " + message);
            }
        });
    }

    private void enterRoom(String code, boolean asHost) {
        currentRoomCode = code;
        isHost = asHost;
        lastSentBidStep = -1;
        lastSentCardNum = 0;
        lastEffectStep = -1;
        lastRevealAnimStep = -1;
        tvHomeStatus.setText("");
        showBasePanel("LOBBY");
        startPolling();
    }

    private void startPolling() {
        pollingActive = true;
        pollHandler.removeCallbacks(pollRunnable);
        pollHandler.post(pollRunnable);
    }

    private void stopPolling() {
        pollingActive = false;
        pollHandler.removeCallbacks(pollRunnable);
    }

    private void fetchRoomSnapshot() {
        if (pollInFlight || currentRoomCode == null) return;
        pollInFlight = true;
        firebase.get(roomPath(currentRoomCode), new FirebaseClient.DataCallback() {
            @Override
            public void onSuccess(String jsonBody) {
                pollInFlight = false;
                if (!pollingActive || jsonBody == null || "null".equals(jsonBody.trim())) return;
                try {
                    RoomSnapshot snap = RoomSnapshot.fromJson(new JSONObject(jsonBody));
                    if (snap.state == null) return;
                    latestSnapshot = snap;
                    isHost = myPlayerId.equals(snap.state.hostId);
                    if (isHost) processHostRules(snap);
                    renderSnapshot(snap);
                } catch (Exception ignored) {
                }
            }

            @Override
            public void onError(String message) {
                pollInFlight = false;
            }
        });
    }

    // ==================== HOST YONETIMI ====================

    private void processHostRules(RoomSnapshot snap) {
        if (hostWriteInFlight) return;
        RoomState s = snap.state;
        if ("BIDDING".equals(s.phase) && GameEngine.allBidsReady(s, snap.actions)) {
            GameEngine.resolveBids(s, snap.actions);
            pushHostState(s);
        }
    }

    private void pushHostState(RoomState state) {
        if (currentRoomCode == null) return;
        hostWriteInFlight = true;
        try {
            firebase.put(roomPath(currentRoomCode) + "/state", state.toJson().toString(),
                    new FirebaseClient.SimpleCallback() {
                        @Override public void onSuccess() { hostWriteInFlight = false; }
                        @Override public void onError(String message) { hostWriteInFlight = false; }
                    });
        } catch (Exception e) {
            hostWriteInFlight = false;
        }
    }

    private void hostStartGame() {
        if (!isHost || latestSnapshot == null) return;
        Map<String, Player> src = !latestSnapshot.lobbyPlayers.isEmpty()
                ? latestSnapshot.lobbyPlayers
                : latestSnapshot.state.players;
        if (src.size() < 2) {
            Toast.makeText(this, "Başlamak için en az 2 şövalye gerekli!", Toast.LENGTH_SHORT).show();
            return;
        }
        RoomState s = latestSnapshot.state;
        GameEngine.startNewGame(s, src);
        firebase.delete(roomPath(currentRoomCode) + "/actions", null);
        pushHostState(s);
    }

    private void hostAdvanceRound() {
        if (!isHost || latestSnapshot == null || hostWriteInFlight) return;
        RoomState s = latestSnapshot.state;
        if (!"REVEAL".equals(s.phase)) return;
        GameEngine.startNextRound(s);
        pushHostState(s);
    }

    private void hostForceAdvance() {
        if (!isHost || latestSnapshot == null || hostWriteInFlight) return;
        RoomState s = latestSnapshot.state;
        if ("BIDDING".equals(s.phase)) {
            GameEngine.resolveBids(s, latestSnapshot.actions);
            pushHostState(s);
        } else if ("REVEAL".equals(s.phase)) {
            GameEngine.startNextRound(s);
            pushHostState(s);
        }
    }

    // ==================== OYUNCU AKSIYONLARI ====================

    private void sendBidCard(int cardNum) {
        if (latestSnapshot == null || currentRoomCode == null) return;
        RoomState s = latestSnapshot.state;
        if (!"BIDDING".equals(s.phase)) return;

        Player me = s.players.get(myPlayerId);
        if (me == null || !me.remainingCards.contains(cardNum)) return;
        if (lastSentBidStep == s.step) return;

        lastSentBidStep = s.step;
        lastSentCardNum = cardNum;
        audio.playCardLock();

        tvBidStatus.setText("Gizli kartın kilitlendi: " + GameModels.warriorEmoji(cardNum) + " " + cardNum
                + " (" + GameModels.warriorName(cardNum) + ") — Diğer şövalyeler bekleniyor!");
        updateHandButtons(me, true, cardNum);

        PlayerAction act = new PlayerAction();
        act.step = s.step;
        act.cardNum = cardNum;
        try {
            firebase.put(roomPath(currentRoomCode) + "/actions/" + myPlayerId, act.toJson().toString(), null);
        } catch (Exception ignored) {
        }
    }

    private void sendReaction(String emoji, String text) {
        if (latestSnapshot == null || currentRoomCode == null) return;
        audio.playClick();
        Player me = latestSnapshot.state.players.get(myPlayerId);
        Reaction r = new Reaction();
        r.ts = System.currentTimeMillis();
        r.senderName = me != null ? me.name : etPlayerName.getText().toString().trim();
        r.senderAvatar = me != null ? me.avatar : GameModels.AVATARS[selectedAvatarIndex];
        r.emoji = emoji;
        r.text = text;
        try {
            firebase.put(roomPath(currentRoomCode) + "/reaction", r.toJson().toString(), null);
        } catch (Exception ignored) {
        }
    }

    // ==================== EKRAN & ANIMASYONLAR ====================

    private void renderSnapshot(RoomSnapshot snap) {
        RoomState s = snap.state;
        triggerEffectsForState(s);

        if ("LOBBY".equals(s.phase)) {
            showBasePanel("LOBBY");
            renderLobby(snap);
        } else if ("GAME_OVER".equals(s.phase)) {
            showBasePanel("GAME_OVER");
            renderGameOver(s);
        } else {
            showBasePanel("GAME");
            renderGame(snap);
        }
    }

    private void triggerEffectsForState(RoomState s) {
        if (s.step == lastEffectStep) return;
        lastEffectStep = s.step;

        if ("GAME_OVER".equals(s.phase)) {
            audio.playVictory();
            fxOverlay.burstConfetti();
        } else if ("REVEAL".equals(s.phase)) {
            if ("ROLLOVER".equals(s.lastResultType)) {
                audio.playClash();
                audio.playRollover();
                fxOverlay.burstClash();
                shakeView(targetCardBox);
            } else if ("CURSE".equals(s.lastResultType)) {
                audio.playCurse();
                fxOverlay.burstCurse();
                shakeView(targetCardBox);
            } else if ("CLASH_WIN".equals(s.lastResultType)) {
                audio.playClash();
                fxOverlay.burstClash();
                pollHandler.postDelayed(new Runnable() {
                    @Override public void run() {
                        audio.playGoldWin();
                        fxOverlay.burstGold();
                    }
                }, 320);
            } else {
                audio.playGoldWin();
                fxOverlay.burstGold();
            }
        } else if ("BIDDING".equals(s.phase)) {
            popView(targetCardBox);
        }
    }

    private void renderLobby(RoomSnapshot snap) {
        tvLobbyCode.setText("ODA KODU: " + currentRoomCode);
        int count = snap.lobbyPlayers.size();
        tvLobbyCount.setText(count + " Şövalye Bağlı");

        layoutLobbyPlayers.removeAllViews();
        int idx = 1;
        for (Player p : snap.lobbyPlayers.values()) {
            TextView tv = new TextView(this);
            String hostTag = p.id.equals(snap.state.hostId) ? "  (Oda Kurucu)" : "";
            tv.setText(idx + ".  " + p.avatar + "  " + p.name + hostTag);
            tv.setTextSize(22f);
            tv.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
            tv.setBackgroundResource(R.drawable.bg_pill);
            tv.setPadding(dp(14), dp(10), dp(14), dp(10));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, 0, 0, dp(8));
            tv.setLayoutParams(lp);
            layoutLobbyPlayers.addView(tv);
            idx++;
        }

        if (isHost) {
            btnStartGame.setVisibility(View.VISIBLE);
            tvLobbyWaiting.setVisibility(View.GONE);
            btnStartGame.setText("\uD83C\uDFF0 KUŞATMAYI BAŞLAT (" + count + " Şövalye)");
        } else {
            btnStartGame.setVisibility(View.GONE);
            tvLobbyWaiting.setVisibility(View.VISIBLE);
        }
    }

    private void renderGame(RoomSnapshot snap) {
        RoomState s = snap.state;
        Player me = s.players.get(myPlayerId);

        // Arka plan lanetli turda mor, normal turda kraliyet laciverti
        rootContainer.setBackgroundColor(s.totalPot < 0
                ? Color.parseColor("#240D33")
                : Color.parseColor("#16122E"));

        tvRoundTitle.setText("Tur " + s.round + "/" + GameEngine.TOTAL_ROUNDS + " — Gizli Kale Kuşatması");
        if (me != null) {
            tvMyGold.setText("Altının: " + me.gold + " \uD83D\uDC51");
        }
        btnHostForce.setVisibility(isHost ? View.VISIBLE : View.GONE);

        // Tezahurat banneri
        if (snap.latestReaction != null && snap.latestReaction.ts > lastReactionTs) {
            lastReactionTs = snap.latestReaction.ts;
            lastReactionShownAt = System.currentTimeMillis();
            tvReactionBanner.setText(snap.latestReaction.senderAvatar + " " + snap.latestReaction.senderName
                    + ":  " + snap.latestReaction.emoji + " " + snap.latestReaction.text);
            tvReactionBanner.setVisibility(View.VISIBLE);
            fxOverlay.floatReaction(snap.latestReaction.emoji);
        } else if (System.currentTimeMillis() - lastReactionShownAt > 3500) {
            tvReactionBanner.setVisibility(View.GONE);
        }

        // Orta Kale/Lanet hedef sahnesi
        siegeTargetView.setTarget(s.totalPot, s.carryOver != 0);
        targetCardBox.setBackgroundResource(s.totalPot < 0 ? R.drawable.bg_card_curse : R.drawable.bg_card_gold);
        tvHeadline.setText(s.headline);
        tvSubline.setText(s.subline);

        // Sag Oyuncu Listesi
        layoutPlayersList.removeAllViews();
        for (Player p : s.getOrderedPlayers()) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            boolean isMe = p.id.equals(myPlayerId);
            row.setBackgroundResource(isMe ? R.drawable.bg_card_gold : R.drawable.bg_pill);
            row.setPadding(dp(8), dp(6), dp(8), dp(6));
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            rlp.setMargins(0, 0, 0, dp(5));
            row.setLayoutParams(rlp);

            String readyMark = "";
            if ("BIDDING".equals(s.phase)) {
                PlayerAction pa = snap.actions.get(p.id);
                if (pa != null && pa.step == s.step && pa.cardNum > 0) {
                    readyMark = "  [Hazır]";
                }
            }

            TextView tvL = new TextView(this);
            tvL.setText(p.avatar + " " + p.name + readyMark);
            tvL.setTextSize(15f);
            tvL.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
            tvL.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            TextView tvR = new TextView(this);
            tvR.setText(p.gold + " \uD83D\uDC51  (" + p.remainingCards.size() + " kart)");
            tvR.setTextSize(13f);
            tvR.setTextColor(ContextCompat.getColor(this, R.color.accent_gold));

            row.addView(tvL);
            row.addView(tvR);
            layoutPlayersList.addView(row);
        }

        // Alt Bolge: BIDDING vs REVEAL
        if ("BIDDING".equals(s.phase)) {
            panelBiddingHand.setVisibility(View.VISIBLE);
            panelRevealArea.setVisibility(View.GONE);

            PlayerAction myAct = snap.actions.get(myPlayerId);
            boolean alreadyBid = (lastSentBidStep == s.step)
                    || (myAct != null && myAct.step == s.step && myAct.cardNum > 0);
            int pickedCard = (myAct != null && myAct.step == s.step) ? myAct.cardNum : lastSentCardNum;

            if (alreadyBid) {
                int readyCount = countReadyBids(s, snap.actions);
                tvBidStatus.setText("Seçimin kilitlendi (" + GameModels.warriorEmoji(pickedCard) + " " + pickedCard
                        + ") — Hazır: " + readyCount + "/" + s.players.size());
            } else {
                tvBidStatus.setText("Aşağıdan 1 gizli savaşçı kartı seç!");
            }
            updateHandButtons(me, alreadyBid, alreadyBid ? pickedCard : 0);
        } else if ("REVEAL".equals(s.phase)) {
            panelBiddingHand.setVisibility(View.GONE);
            panelRevealArea.setVisibility(View.VISIBLE);
            tvBidStatus.setText("Kartlar açıldı! Rakiplerinin hangi kartları harcadığını aklında tut!");

            boolean animateNow = (lastRevealAnimStep != s.step);
            if (animateNow) lastRevealAnimStep = s.step;
            renderRevealCards(s.lastBids, animateNow);

            if (isHost) {
                btnNextRound.setVisibility(View.VISIBLE);
                tvWaitNextRound.setVisibility(View.GONE);
                btnNextRound.setText(s.round >= GameEngine.TOTAL_ROUNDS
                        ? "\uD83C\uDFC6 KRALLIK PODYUMUNU GÖSTER"
                        : "SONRAKİ TURA GEÇ (" + (s.round + 1) + "/" + GameEngine.TOTAL_ROUNDS + ")");
            } else {
                btnNextRound.setVisibility(View.GONE);
                tvWaitNextRound.setVisibility(View.VISIBLE);
            }
        }
    }

    private void updateHandButtons(Player me, boolean locked, int pickedCard) {
        for (int i = 0; i < 12; i++) {
            int num = i + 1;
            Button b = warriorButtons[i];
            boolean available = (me != null && me.remainingCards.contains(num));
            if (!available) {
                b.setEnabled(false);
                b.setAlpha(0.24f);
                b.setBackgroundResource(R.drawable.bg_pill);
            } else if (locked) {
                b.setEnabled(false);
                b.setAlpha(num == pickedCard ? 1.0f : 0.45f);
                b.setBackgroundResource(num == pickedCard ? R.drawable.bg_btn_green : tierDrawable(num));
            } else {
                b.setEnabled(true);
                b.setAlpha(1.0f);
                b.setBackgroundResource(tierDrawable(num));
            }
        }
    }

    private int tierDrawable(int cardNum) {
        if (cardNum <= 4) return R.drawable.bg_btn_green;
        if (cardNum <= 8) return R.drawable.bg_btn_blue;
        if (cardNum <= 10) return R.drawable.bg_btn_purple;
        return R.drawable.bg_btn_gold;
    }

    private void renderRevealCards(List<RevealBid> bids, boolean animateNow) {
        layoutRevealCards.removeAllViews();
        for (int i = 0; i < bids.size(); i++) {
            RevealBid b = bids.get(i);
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setGravity(Gravity.CENTER);
            card.setPadding(dp(4), dp(4), dp(4), dp(4));

            int bg;
            String tag;
            int tagColor;
            if ("WIN".equals(b.status)) {
                bg = R.drawable.bg_btn_green;
                tag = "\uD83D\uDC51 KAZANDI";
                tagColor = Color.rgb(255, 240, 140);
            } else if ("CLASH".equals(b.status)) {
                bg = R.drawable.bg_card_danger;
                tag = "\uD83D\uDCA5 İPTAL";
                tagColor = Color.rgb(255, 160, 175);
            } else if ("CURSE".equals(b.status)) {
                bg = R.drawable.bg_card_curse;
                tag = "\uD83D\uDC7B LANET";
                tagColor = Color.rgb(235, 180, 255);
            } else {
                bg = R.drawable.bg_pill;
                tag = "Güvende";
                tagColor = Color.rgb(195, 195, 225);
            }
            card.setBackgroundResource(bg);

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f);
            lp.setMargins(dp(3), 0, dp(3), 0);
            card.setLayoutParams(lp);

            TextView tvWho = new TextView(this);
            tvWho.setText(b.playerAvatar + " " + b.playerName);
            tvWho.setSingleLine(true);
            tvWho.setGravity(Gravity.CENTER);
            tvWho.setTextColor(Color.WHITE);
            tvWho.setTextSize(12f);

            TextView tvCard = new TextView(this);
            tvCard.setText(GameModels.warriorEmoji(b.cardNum) + " " + b.cardNum);
            tvCard.setGravity(Gravity.CENTER);
            tvCard.setTextColor(Color.WHITE);
            tvCard.setTextSize(20f);

            TextView tvTag = new TextView(this);
            tvTag.setText(tag);
            tvTag.setGravity(Gravity.CENTER);
            tvTag.setTextColor(tagColor);
            tvTag.setTextSize(11f);

            card.addView(tvWho);
            card.addView(tvCard);
            card.addView(tvTag);
            layoutRevealCards.addView(card);

            if (animateNow) {
                if ("CLASH".equals(b.status)) shakeView(card);
                else popView(card);
            }
        }
    }

    private void renderGameOver(RoomState s) {
        List<Player> ranked = GameEngine.getLeaderboard(s);
        layoutPodiumList.removeAllViews();

        for (int i = 0; i < ranked.size(); i++) {
            Player p = ranked.get(i);
            String rank = (i == 0) ? "\uD83C\uDFC6 1." : (i == 1 ? "\u2B50 2." : (i == 2 ? "\uD83C\uDF1F 3." : (i + 1) + "."));
            String badge = GameEngine.getFunBadge(p, ranked);

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setBackgroundResource(i == 0 ? R.drawable.bg_card_gold : R.drawable.bg_pill);
            row.setPadding(dp(16), dp(12), dp(16), dp(12));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, 0, 0, dp(9));
            row.setLayoutParams(lp);

            TextView tvName = new TextView(this);
            tvName.setText(rank + "  " + p.avatar + " " + p.name + "   (" + badge + ")");
            tvName.setTextSize(19f);
            tvName.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
            tvName.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            TextView tvScore = new TextView(this);
            tvScore.setText(p.gold + " \uD83D\uDC51");
            tvScore.setTextSize(23f);
            tvScore.setTextColor(ContextCompat.getColor(this, R.color.accent_gold));

            row.addView(tvName);
            row.addView(tvScore);
            layoutPodiumList.addView(row);
        }

        btnPlayAgain.setVisibility(isHost ? View.VISIBLE : View.GONE);
    }

    private int countReadyBids(RoomState s, Map<String, PlayerAction> actions) {
        int c = 0;
        for (Player p : s.players.values()) {
            PlayerAction a = actions.get(p.id);
            if (a != null && a.step == s.step && a.cardNum > 0) c++;
        }
        return c;
    }

    private void popView(View v) {
        v.setScaleX(0.75f);
        v.setScaleY(0.75f);
        ObjectAnimator sx = ObjectAnimator.ofFloat(v, "scaleX", 0.75f, 1.0f);
        ObjectAnimator sy = ObjectAnimator.ofFloat(v, "scaleY", 0.75f, 1.0f);
        AnimatorSet set = new AnimatorSet();
        set.playTogether(sx, sy);
        set.setDuration(360);
        set.setInterpolator(new OvershootInterpolator(1.5f));
        set.start();
    }

    private void shakeView(View v) {
        ObjectAnimator sh = ObjectAnimator.ofFloat(
                v, "translationX", 0f, -16f, 16f, -12f, 12f, -6f, 6f, 0f);
        sh.setDuration(420);
        sh.start();
    }

    private void confirmLeaveGame() {
        new AlertDialog.Builder(this)
                .setTitle("Kuşatmadan Çık")
                .setMessage("Ana menüye dönmek istiyor musun?")
                .setPositiveButton("Evet, Çık", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) { leaveRoomToHome(); }
                })
                .setNegativeButton("İptal", null)
                .show();
    }

    private void leaveRoomToHome() {
        stopPolling();
        currentRoomCode = null;
        isHost = false;
        latestSnapshot = null;
        showingHowToPlay = false;
        rootContainer.setBackgroundColor(ContextCompat.getColor(this, R.color.bg_royal));
        showBasePanel("HOME");
    }

    private void showBasePanel(String name) {
        activeBasePanel = name;
        updateVisiblePanels();
    }

    private void updateVisiblePanels() {
        panelHowToPlay.setVisibility(showingHowToPlay ? View.VISIBLE : View.GONE);
        panelHome.setVisibility(!showingHowToPlay && "HOME".equals(activeBasePanel) ? View.VISIBLE : View.GONE);
        panelLobby.setVisibility(!showingHowToPlay && "LOBBY".equals(activeBasePanel) ? View.VISIBLE : View.GONE);
        panelGame.setVisibility(!showingHowToPlay && "GAME".equals(activeBasePanel) ? View.VISIBLE : View.GONE);
        panelGameOver.setVisibility(!showingHowToPlay && "GAME_OVER".equals(activeBasePanel) ? View.VISIBLE : View.GONE);
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    @Override
    public void onBackPressed() {
        if (showingHowToPlay) {
            showingHowToPlay = false;
            updateVisiblePanels();
            return;
        }
        super.onBackPressed();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        stopPolling();
        if (firebase != null) firebase.shutdown();
        if (audio != null) audio.shutdown();
    }
}
