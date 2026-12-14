import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.List;

public class JpegDisplay extends JpegDisplayDemo {
    @Override
    BufferedImage setTransparency(BufferedImage back, BufferedImage foreground, List<Integer> list) {
        if (back == null) { return foreground; }
        if (foreground == null) { return back; }

        int width = foreground.getWidth();
        int height = foreground.getHeight();

        BufferedImage result = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);

        Graphics2D g = result.createGraphics();
        g.drawImage(back, 0, 0, width, height, null);
        g.dispose();

        for (int y = 0; y < height; y++) {
            int slice = y / 16;
            boolean lost = list != null && list.contains(slice);

            if (!lost) {
                for (int x = 0; x < width; x++) {
                    result.setRGB(x, y, foreground.getRGB(x, y));
                }
            }
        }
        return result;
    }
}