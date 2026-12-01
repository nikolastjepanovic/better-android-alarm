import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.File;

/**
 * PNG ikone za Android 5-7 (Android 8+ koristi adaptivnu vektorsku ikonu).
 * Pokretanje: java tools/IconGen.java res
 */
public class IconGen {
    public static void main(String[] a) throws Exception {
        String res = a.length > 0 ? a[0] : "res";
        String[] dirs = {"mdpi", "hdpi", "xhdpi", "xxhdpi", "xxxhdpi"};
        int[] sizes = {48, 72, 96, 144, 192};
        for (int i = 0; i < dirs.length; i++) {
            File d = new File(res, "mipmap-" + dirs[i]);
            d.mkdirs();
            ImageIO.write(draw(sizes[i]), "png", new File(d, "ic_launcher.png"));
        }
    }

    static BufferedImage draw(int s) {
        BufferedImage img = new BufferedImage(s, s, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        double u = s / 48.0; // crtamo u mreži 48x48
        g.scale(u, u);
        g.setColor(new Color(0x0C1210));
        g.fill(new Ellipse2D.Double(2, 2, 44, 44));
        Color orange = new Color(0x3EE58A);
        g.setColor(orange);
        // zvonca
        g.fill(new Arc2D.Double(9, 8, 12, 12, 45, 180, Arc2D.CHORD));
        g.fill(new Arc2D.Double(27, 8, 12, 12, -45, 180, Arc2D.CHORD));
        // brojčanik
        g.setStroke(new BasicStroke(3f));
        g.draw(new Ellipse2D.Double(12, 13, 24, 24));
        // kazaljke
        g.setStroke(new BasicStroke(2.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new Line2D.Double(24, 25, 24, 18));
        g.draw(new Line2D.Double(24, 25, 29, 28));
        g.dispose();
        return img;
    }
}
