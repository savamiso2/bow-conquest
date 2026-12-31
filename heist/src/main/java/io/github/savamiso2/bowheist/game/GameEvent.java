package io.github.savamiso2.bowheist.game;

/** 1ラウンドに1回起きる特殊イベント。ticks は続く長さ（0 はその場で起きて終わり）。 */
public enum GameEvent {
    WANTED("wanted", "WANTED", "comeback.wanted", 0),
    BLACKOUT("blackout", "停電", "events.blackout", 600),
    RAIN("rain", "宝の雨", "events.rain", 260),
    GRAVITY("gravity", "無重力", "events.gravity", 400);

    public final String id, name, path;
    public final int ticks;

    GameEvent(String id, String name, String path, int ticks) {
        this.id = id;
        this.name = name;
        this.path = path;
        this.ticks = ticks;
    }

    public static GameEvent byId(String id) {
        for (GameEvent e : values()) if (e.id.equalsIgnoreCase(id) || e.name.equals(id)) return e;
        return null;
    }
}
