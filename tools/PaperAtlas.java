import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.Random;
import javax.imageio.ImageIO;

/** A seamless 256x256 sheet of warm, uncoated stock. All icons are drawn by the game. */
class PaperAtlas {
    private static final Random rng = new Random(40517);
    private static final double[][] pulp = new double[256][256];

    // Small matted patches of overlapping pulp. Their boundaries are stepped at the GUI pixel grid.
    static void patch(int width, int height, double weight) {
        int x=rng.nextInt(256),y=rng.nextInt(256);
        for (int r=0;r<height;r++) {
            x+=rng.nextInt(3)-1;
            int len=width-rng.nextInt(width/3+1);
            for (int s=0;s<len;s++) pulp[(y+r)&255][(x+s)&255]+=weight;
        }
    }
    static int channel(double v) {return Math.max(0,Math.min(255,(int)Math.round(v)));}

    public static void main(String[] args) throws Exception {
        var stock=new BufferedImage(256,256,BufferedImage.TYPE_INT_ARGB);
        for(int i=0;i<1200;i++) patch(10+rng.nextInt(17),3+rng.nextInt(9),rng.nextDouble()*3.6-1.8);
        for(int i=0;i<3600;i++) patch(2+rng.nextInt(6),1+rng.nextInt(3),rng.nextDouble()*6-3);
        for(int i=0;i<840;i++) patch(1+rng.nextInt(4),1,rng.nextBoolean()?6:-8);
        for(int y=0;y<256;y++) for(int x=0;x<256;x++) {
            double v=Math.max(-14,Math.min(12,pulp[y][x]+rng.nextInt(5)-2));
            stock.setRGB(x,y,0xff000000 | channel(248+v*.75)<<16 | channel(236+v)<<8 | channel(207+v*1.2));
        }
        Path file=Path.of(args[0]);
        Files.createDirectories(file.getParent());
        ImageIO.write(stock,"png",file.toFile());
    }
}
