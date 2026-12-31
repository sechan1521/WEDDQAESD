package me.user.chosungroulette;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

import java.io.File;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;

public class ChosungRoulettePlugin extends JavaPlugin {

    private final Map<Location, BlockData> backupBlocks = new HashMap<>();
    private final Map<String, String> koreanNames = new HashMap<>();
    private final Random random = new Random();
    private List<Character> pool = new ArrayList<>();
    private BukkitTask loopTask;
    private boolean running = false;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        loadKoreanNames();
        loadPool();
        getLogger().info("ChosungRoulette enabled!");
    }

    @Override
    public void onDisable() {
        stopLoop();
        restoreBlocks();
    }

    private void loadKoreanNames() {
        File customFile = new File(getDataFolder(), "ko_kr_blocks.json");
        if (!customFile.exists()) {
            saveResource("ko_kr_blocks.json", false);
        }
        try (var reader = new InputStreamReader(getResource("ko_kr_blocks.json"), StandardCharsets.UTF_8)) {
            StringBuilder sb = new StringBuilder();
            int ch;
            while ((ch = reader.read()) != -1) sb.append((char) ch);
            String json = sb.toString().trim();
            json = json.substring(1, json.length() - 1);
            for (String entry : json.split(",")) {
                String[] kv = entry.split(":", 2);
                if (kv.length == 2) {
                    String k = kv[0].trim().replaceAll("^\"|\"$", "");
                    String v = kv[1].trim().replaceAll("^\"|\"$", "");
                    koreanNames.put(k, v);
                }
            }
        } catch (Exception e) {
            getLogger().warning("Failed to load ko_kr_blocks.json: " + e.getMessage());
        }
    }

    private void loadPool() {
        pool.clear();
        for (String s : getConfig().getStringList("pool")) {
            if (!s.isEmpty()) pool.add(s.charAt(0));
        }
        if (pool.isEmpty()) {
            for (char c : new char[]{'ㄱ','ㄴ','ㄷ','ㄹ','ㅁ','ㅂ','ㅅ','ㅇ','ㅈ','ㅊ','ㅋ','ㅌ','ㅍ','ㅎ'}) {
                pool.add(c);
            }
        }
    }

    public void startLoop() {
        if (running) return;
        running = true;
        long periodTicks = getConfig().getLong("interval-seconds", 30) * 20L;
        loopTask = new BukkitRunnable() {
            @Override
            public void run() {
                spinOnce();
            }
        }.runTaskTimer(this, 20L, periodTicks);
    }

    public void stopLoop() {
        running = false;
        if (loopTask != null) {
            loopTask.cancel();
            loopTask = null;
        }
    }

    public void spinOnce() {
        if (getConfig().getBoolean("restore-before-spin", true)) {
            restoreBlocks();
        }
        new BukkitRunnable() {
            int ticks = 0;
            char chosen = 'ㄱ';

            @Override
            public void run() {
                if (ticks < 20) {
                    chosen = pool.get(random.nextInt(pool.size()));
                    for (Player p : Bukkit.getOnlinePlayers()) {
                        p.sendTitle("§e[ §f" + chosen + " §e]", "§7초성 룰렛 돌아가는 중...", 0, 10, 0);
                        p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_HAT, 1f, 1.5f);
                    }
                    ticks++;
                } else {
                    char target = HangulUtils.normalizeJamo(chosen);
                    for (Player p : Bukkit.getOnlinePlayers()) {
                        p.sendTitle("§c[ §f" + chosen + " §c]", "§f'" + chosen + "' 초성 블록만 남습니다!", 5, 40, 10);
                        p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.2f);
                        filterBlocksAround(p, target);
                    }
                    cancel();
                }
            }
        }.runTaskTimer(this, 0L, 2L);
    }

    private void filterBlocksAround(Player player, char targetInitial) {
        int rXZ = getConfig().getInt("radius-xz", 24);
        int rY = getConfig().getInt("radius-y", 14);
        Location center = player.getLocation();
        int cx = center.getBlockX(), cy = center.getBlockY(), cz = center.getBlockZ();

        for (int x = cx - rXZ; x <= cx + rXZ; x++) {
            for (int y = Math.max(center.getWorld().getMinHeight(), cy - rY);
                 y <= Math.min(center.getWorld().getMaxHeight() - 1, cy + rY); y++) {
                for (int z = cz - rXZ; z <= cz + rXZ; z++) {
                    Block block = center.getWorld().getBlockAt(x, y, z);
                    Material type = block.getType();
                    if (type.isAir()) continue;

                    String ko = koreanNames.get(type.name());
                    char initial = (ko != null)
                        ? HangulUtils.normalizeJamo(HangulUtils.getInitial(ko))
                        : HangulUtils.normalizeJamo(HangulUtils.getInitial(type.name()));

                    if (initial != targetInitial) {
                        backupBlocks.putIfAbsent(block.getLocation(), block.getBlockData());
                        block.setType(Material.AIR, false);
                    }
                }
            }
        }
    }

    public void restoreBlocks() {
        for (Map.Entry<Location, BlockData> e : backupBlocks.entrySet()) {
            e.getKey().getBlock().setBlockData(e.getValue(), false);
        }
        backupBlocks.clear();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (args.length == 0) return false;
        switch (args[0].toLowerCase()) {
            case "start" -> { startLoop(); sender.sendMessage("§a초성 룰렛 시작!"); }
            case "stop" -> { stopLoop(); sender.sendMessage("§e초성 룰렛 정지!"); }
            case "spin" -> { spinOnce(); sender.sendMessage("§a즉시 룰렛 실행!"); }
            case "restore" -> { restoreBlocks(); sender.sendMessage("§b블록 복구 완료!"); }
            default -> { return false; }
        }
        return true;
    }
}
