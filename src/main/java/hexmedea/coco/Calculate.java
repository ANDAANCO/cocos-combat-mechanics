package hexmedea.coco;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import static hexmedea.coco.Mitigation.*;

/** Command-line and batch reader. This sample profile translates levels into points exactly once. */
public final class Calculate {
    public static final String USAGE = "physical|magic raw netDefense toughness protection resistanceLevel barkLevel [penetration [K]]";
    private Calculate() {}

    public static Result calculate(String... x) {
        if (x.length < 7 || x.length > 9) throw new IllegalArgumentException(USAGE);
        Channel kind = switch (x[0]) {
            case "physical" -> PHYSICAL;
            case "magic" -> MAGIC;
            default -> throw new IllegalArgumentException(USAGE);
        };
        double raw = Double.parseDouble(x[1]);
        double net = Double.parseDouble(x[2]);
        double tough = Double.parseDouble(x[3]);
        double prot = Double.parseDouble(x[4]);
        int res = Integer.parseInt(x[5]), bark = Integer.parseInt(x[6]);
        if (res < 0 || bark < 0) throw new IllegalArgumentException("negative level");
        double pen = x.length >= 8 ? Double.parseDouble(x[7]) : 0;
        Rules r = x.length < 9 ? K10 : new Rules(Double.parseDouble(x[8]),
            K10.protectionScale(), K10.effectScale(), K10.toughnessScale());
        return quote(r, new Part(raw,kind,new Defense(net,tough,prot,3.0*res+2.0*bark,0,pen)));
    }
    public static String display(Result r) {
        return String.format(Locale.ROOT,"A=%.6f B=%.6f C=%.6f link=%.6f E=%.6f damage=%.10g remaining=%.10g",
            r.a(),r.b(),r.c(),r.synergy(),r.effectiveLife(),r.damage(),1/r.effectiveLife());
    }
    public static void main(String[] args) throws IOException {
        if (args.length == 0 || args[0].equals("--help")) {
            System.out.println(USAGE + "\n--batch: one example per line, numeric TSV output"); return;
        }
        if (!args[0].equals("--batch")) {
            System.out.println(display(calculate(args))); return;
        }
        BufferedReader input = new BufferedReader(new InputStreamReader(System.in,StandardCharsets.UTF_8));
        System.out.println("A\tB\tC\tlink\tE\tdamage");
        for (String line; (line = input.readLine()) != null; ) {
            if (line.isBlank()) continue;
            Result r = calculate(line.trim().split("\\s+"));
            System.out.println(r.a()+"\t"+r.b()+"\t"+r.c()+"\t"+r.synergy()+"\t"+r.effectiveLife()+"\t"+r.damage());
        }
    }
}
