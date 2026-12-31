package hexmedea.coco.forge;

/** One immutable decision per JVM, shared by Mixin selection, server startup and hit handling. */
public final class Compatibility {
    private Compatibility() {}
    public static final String REQUEST = System.getProperty("coco.mode","auto").trim().toLowerCase(java.util.Locale.ROOT);
    public static final boolean STATS = flag("stats"), GUARD = flag("guard"), PANEL = flag("panel");
    public static final boolean MOB_RESISTANCE = flag("mobResistance");
    private static boolean flag(String key) {
        return Boolean.parseBoolean(System.getProperty("coco."+key,"true"));
    }
    private static final boolean ACTIVE = switch (REQUEST) {
        case "auto","pack","vanilla" -> true;
        case "off","shadow" -> false;
        default -> { System.err.println("COCO_MODE_UNKNOWN "+REQUEST+" (damage disabled)"); yield false; }
    };
    private static final Bridges FOUND = Bridges.inspect(ACTIVE, ACTIVE && !"vanilla".equals(REQUEST), STATS);
    public static boolean active() { return ACTIVE; }
    public static boolean pack() { return FOUND.payment(); }
    public static boolean playerArmor() { return FOUND.playerArmor(); }
    public static boolean swiftArmor() { return FOUND.swiftArmor(); }
    public static boolean armor() { return FOUND.armor(); }
    public static boolean companionArmor() { return FOUND.companionArmor(); }
    public static boolean tempo() { return FOUND.tempo(); }
    public static boolean coffer() { return FOUND.coffer(); }
    public static boolean hostArmor() { return FOUND.hostArmor(); }
    public static boolean oak() { return FOUND.oak(); }
    public static boolean spells() { return FOUND.spells(); }
    public static boolean codex() { return FOUND.codex(); }
    public static boolean school() { return FOUND.school(); }
    public static boolean afflictions() { return FOUND.afflictions(); }
    public static boolean mixed() { return FOUND.mixed(); }
    public static boolean mana() { return FOUND.mana(); }
    public static boolean strain() { return FOUND.strain(); }
    public static boolean charms() { return FOUND.charms(); }
    public static boolean maidMeals() { return FOUND.meals(); }
    public static String status() {
        return "stats="+STATS+" guard="+GUARD+" panel="+PANEL+" mobResistance="+(ACTIVE && MOB_RESISTANCE)+" "+FOUND;
    }
}
