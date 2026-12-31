package hexmedea.coco;

/** All coefficients are absolute. Spell power uses the host's multiplier, resistance uses points. */
public final class Stats {
    private Stats() {}
    public static final double HEALTH=1, REGEN=.01, ATTACK=.01;
    public static final double ARMOR=.2, SPEED=.01, MOVE=.00003;
    public static final double MANA=6, RESIST=.3, POWER=.001;

    /** Only armor-derived resistance caps at 50. All other sources stack independently. */
    public static double armorResistance(double armor) {
        return Double.isFinite(armor) ? 2.5*Math.max(0,Math.min(20,armor)) : 0;
    }

    public record Points(double strength, double agility, double intelligence) {
        public static final Points ZERO=new Points(0,0,0);
        public Points {
            if (!valid(strength) || !valid(agility) || !valid(intelligence))
                throw new IllegalArgumentException("invalid player points");
        }
        private static boolean valid(double x) { return Double.isFinite(x) && x>=0 && x<=Double.MAX_VALUE/MANA; }
        public Bonuses bonuses() {
            return new Bonuses(strength*HEALTH,strength*REGEN,strength*ATTACK,
                agility*ARMOR,agility*SPEED,agility*MOVE,intelligence*MANA,intelligence*RESIST,intelligence*POWER);
        }
    }
    public record Bonuses(double health,double regen,double attack,double armor,double attackSpeed,
                          double movement,double mana,double resistance,double spellPower) {}
}
