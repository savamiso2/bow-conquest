package io.github.savamiso2.bowheist.world;

import io.github.savamiso2.bowheist.game.Side;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.util.BoundingBox;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.zip.GZIPInputStream;

/**
 * 手作りマップ。tools/export_map.js が書き出した maps/*.map（ブロックと、出発地点・門・搬入口・戦利品の場所）を読んで組み立てる。
 * 中身は赤側だけを持ち、青側の場所は点対称で求める（ブロックは両側ぶん入っている）。
 */
public final class HandMap {
    /** マップの一番下の高さ。 */
    private static final int BASE = 52;

    private HandMap() {}

    /** その名前の手作りマップがあれば組み立てて返す。なければ null。 */
    public static Floor build(World world, int index, String name) {
        try (DataInputStream in = open(name)) {
            return in == null ? null : read(world, index, in);
        } catch (IOException e) {
            throw new IllegalStateException("マップ " + name + " を読めません", e);
        }
    }

    /** ブロックだけを、北西の下の角を (ox, base, oz) にして組み立てる（ロビー用）。 */
    public static void place(World world, String name, int ox, int base, int oz) {
        try (DataInputStream in = open(name)) {
            if (in == null) throw new IOException("ファイルがない");
            int[] size = size(in);
            blocks(world, in, size, ox, base, oz);
        } catch (IOException e) {
            throw new IllegalStateException("マップ " + name + " を読めません", e);
        }
    }

    private static DataInputStream open(String name) throws IOException {
        InputStream raw = HandMap.class.getResourceAsStream("/maps/" + name + ".map");
        return raw == null ? null : new DataInputStream(new GZIPInputStream(raw, 1 << 16));
    }

    /** 東西・高さ・南北。 */
    private static int[] size(DataInputStream in) throws IOException {
        if (in.readInt() != 1) throw new IOException("知らない形式");
        return new int[]{in.readInt(), in.readInt(), in.readInt()};
    }

    private static void blocks(World world, DataInputStream in, int[] size, int ox, int base, int oz) throws IOException {
        int w = size[0], d = size[2];
        BlockData[] palette = new BlockData[in.readInt()];
        for (int i = 0; i < palette.length; i++) palette[i] = Bukkit.createBlockData(in.readUTF());
        int runs = in.readInt(), at = 0;
        for (int r = 0; r < runs; r++) {
            BlockData b = palette[in.readInt()];
            // 前の試合で組んだままの所は触らない（2試合目からはほぼ一瞬で終わる）
            for (int n = in.readInt(); n > 0; n--, at++) {
                Block block = world.getBlockAt(ox + at % w, base + at / (w * d), oz + at / w % d);
                if (block.getType() != b.getMaterial() || !block.getBlockData().equals(b)) block.setBlockData(b, false);
            }
        }
    }

    private static Floor read(World world, int index, DataInputStream in) throws IOException {
        int[] size = size(in);
        int w = size[0], d = size[2];
        int ox = 0, oz = index * Dungeon.FLOOR_GAP;
        Floor f = new Floor(index, world, ox, oz, w, d);

        blocks(world, in, size, ox, BASE, oz);

        Location red = point(f, in);
        red.setYaw(-90);
        Location blue = Dungeon.mirror(f, red);
        blue.setYaw(90);
        f.spawn.put(Side.RED, red);
        f.spawn.put(Side.BLUE, blue);

        for (int n = in.readInt(); n > 0; n--) {
            int x0 = in.readInt(), y0 = in.readInt() + BASE, z0 = in.readInt(), x1 = in.readInt() + 1, y1 = in.readInt() + BASE + 1, z1 = in.readInt() + 1;
            f.gates.add(new BoundingBox(ox + x0, y0, oz + z0, ox + x1, y1, oz + z1));
            f.gates.add(new BoundingBox(ox + w - x1, y0, oz + d - z1, ox + w - x0, y1, oz + d - z0));
        }
        for (int n = in.readInt(); n > 0; n--) {
            in.readUTF(); // 場所の名前（今は使わない）
            Location c = point(f, in);
            f.exits.add(exit(Side.RED, c));
            f.exits.add(exit(Side.BLUE, Dungeon.mirror(f, c)));
        }
        for (int n = in.readInt(); n > 0; n--) {
            Floor.Zone zone = switch (in.readUTF()) {
                case "own" -> Floor.Zone.OWN;
                case "mid" -> Floor.Zone.MIDDLE;
                case "top" -> Floor.Zone.TOP;
                default -> Floor.Zone.CENTER;
            };
            String group = in.readUTF();
            f.spots.add(new Floor.Spot(point(f, in), zone, group));
        }
        return f;
    }

    private static Location point(Floor f, DataInputStream in) throws IOException {
        return new Location(f.world, f.ox + in.readDouble(), BASE + in.readDouble(), f.oz + in.readDouble());
    }

    private static Floor.Exit exit(Side side, Location c) {
        return new Floor.Exit(side, new BoundingBox(c.getX() - 1.5, c.getY(), c.getZ() - 1.5, c.getX() + 1.5, c.getY() + 2, c.getZ() + 1.5), c);
    }
}
