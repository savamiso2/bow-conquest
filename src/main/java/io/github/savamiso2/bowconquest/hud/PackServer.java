package io.github.savamiso2.bowconquest.hud;

import com.sun.net.httpserver.HttpServer;
import io.github.savamiso2.bowconquest.BowConquestPlugin;
import io.github.savamiso2.bowconquest.Settings;
import io.papermc.paper.event.connection.configuration.AsyncPlayerConnectionConfigureEvent;
import net.kyori.adventure.resource.ResourcePackInfo;
import net.kyori.adventure.resource.ResourcePackRequest;
import net.kyori.adventure.resource.ResourcePackStatus;
import net.kyori.adventure.text.Component;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;

import java.io.InputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;

/**
 * リソースパックの配信。jar に同梱した pack.zip を内蔵HTTPサーバーで配り、
 * 入場前（設定フェーズ）に送って、適用が終わるまで待ってから入場させる。
 */
public final class PackServer implements Listener {
    private final BowConquestPlugin plugin;
    private HttpServer http;
    private byte[] bytes;
    private String sha1;
    private URI uri;
    private String path;

    public PackServer(BowConquestPlugin plugin) {
        this.plugin = plugin;
    }

    public void start() {
        Settings s = plugin.settings();
        if (!s.packEnabled) return;
        try {
            Path external = plugin.getDataFolder().toPath().resolve("pack.zip");
            if (Files.exists(external)) {
                bytes = Files.readAllBytes(external);
            } else {
                try (InputStream in = plugin.getResource("pack.zip")) {
                    if (in == null) {
                        plugin.getLogger().warning("pack.zip が jar に入っていません。リソースパックは配信しません");
                        return;
                    }
                    bytes = in.readAllBytes();
                }
            }
            sha1 = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-1").digest(bytes));
            if (!s.packUrl.isEmpty()) {
                uri = URI.create(s.packUrl);
                plugin.getLogger().info("リソースパックは外部URLから配信します: " + s.packUrl + "（SHA-1 " + sha1 + "）");
                return;
            }
            http = HttpServer.create(new InetSocketAddress(s.packPort), 0);
            http.createContext("/", ex -> {
                try (ex) {
                    if (!ex.getRequestURI().getPath().startsWith("/pack")) {
                        ex.sendResponseHeaders(404, -1);
                        return;
                    }
                    ex.getResponseHeaders().add("Content-Type", "application/zip");
                    ex.sendResponseHeaders(200, bytes.length);
                    ex.getResponseBody().write(bytes);
                }
            });
            http.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
            http.start();
            path = "/pack-" + sha1.substring(0, 12) + ".zip";
            uri = URI.create("http://" + (s.packHost.isEmpty() ? "localhost" : s.packHost) + ":" + s.packPort + path);
            plugin.getLogger().info("リソースパックを配信中（ポート " + s.packPort + "）。"
                    + (s.packHost.isEmpty() ? "アドレスはプレイヤーが接続に使ったものを使います" : "アドレス: " + s.packHost));
        } catch (Exception e) {
            plugin.getLogger().log(Level.WARNING, "リソースパックの配信を始められませんでした", e);
            uri = null;
        }
    }

    public void stop() {
        if (http != null) http.stop(0);
        http = null;
    }

    public boolean active() {
        return uri != null;
    }

    public ResourcePackRequest request(CompletableFuture<Boolean> done, URI uri) {
        Settings s = plugin.settings();
        return ResourcePackRequest.resourcePackRequest()
                .packs(ResourcePackInfo.resourcePackInfo()
                        .id(UUID.nameUUIDFromBytes(("bowconquest:" + sha1).getBytes()))
                        .uri(uri)
                        .hash(sha1)
                        .build())
                .required(s.packRequired)
                .replace(false)
                .prompt(Component.text(s.packPrompt))
                .callback((id, status, audience) -> {
                    if (!status.intermediate()) done.complete(status == ResourcePackStatus.SUCCESSFULLY_LOADED);
                })
                .build();
    }

    /** 入場前に送って、適用が終わるまで（最大60秒）待つ。 */
    @EventHandler
    public void onConfigure(AsyncPlayerConnectionConfigureEvent e) {
        if (!active()) return;
        CompletableFuture<Boolean> done = new CompletableFuture<>();
        URI target = uri;
        // public-host を書いていなければ、プレイヤーが接続に使ったアドレス（サーバー一覧に入れたもの）で配る
        if (plugin.settings().packHost.isEmpty() && path != null) {
            java.net.InetSocketAddress vh = e.getConnection().getVirtualHost();
            String host = vh == null ? "localhost" : vh.getHostString();
            if (host.endsWith(".")) host = host.substring(0, host.length() - 1);
            if (host.contains(":")) host = "[" + host + "]";
            target = URI.create("http://" + host + ":" + plugin.settings().packPort + path);
        }
        e.getConnection().getAudience().sendResourcePacks(request(done, target));
        try {
            done.get(60, TimeUnit.SECONDS);
        } catch (Exception ignored) {
            // タイムアウトや切断。required ならクライアント側で切断される
        }
    }
}
