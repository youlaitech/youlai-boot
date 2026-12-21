package com.youlai.boot.auth.password.captcha;

import cn.hutool.captcha.AbstractCaptcha;
import cn.hutool.captcha.generator.CodeGenerator;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.geom.QuadCurve2D;
import java.awt.image.BufferedImage;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 现代风格验证码：粗体字形搭配马卡龙高饱和配色
 *
 * @author Ray.Hao
 * @since 4.17.0
 */
public class ModernCaptcha extends AbstractCaptcha {

    private static final long serialVersionUID = 1L;

    /** 马卡龙高饱和配色 */
    private static final Color[] PALETTE = {
            new Color(0xFF, 0x5A, 0x6E),
            new Color(0xFF, 0x8A, 0x3D),
            new Color(0xF5, 0xB3, 0x01),
            new Color(0x22, 0xC5, 0x5E),
            new Color(0x06, 0xB6, 0xD4),
            new Color(0x4F, 0x7C, 0xFF),
            new Color(0xA8, 0x55, 0xF7)
    };

    public ModernCaptcha(int width, int height, CodeGenerator generator, int interfereCount) {
        super(width, height, generator, interfereCount);
    }

    @Override
    protected Image createImage(String code) {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g.setColor(background != null ? background : Color.WHITE);
            g.fillRect(0, 0, width, height);

            drawConfetti(g);
            drawInterfere(g);
            drawText(g, code);
        } finally {
            g.dispose();
        }
        return image;
    }

    /**
     * 低透明度彩色圆点，替代原干扰圆环
     */
    private void drawConfetti(Graphics2D g) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        for (int i = 0; i < 10; i++) {
            Color color = PALETTE[random.nextInt(PALETTE.length)];
            int radius = random.nextInt(1, 3);
            int x = random.nextInt(width);
            int y = random.nextInt(height);
            g.setColor(new Color(color.getRed(), color.getGreen(), color.getBlue(), 45));
            g.fillOval(x - radius, y - radius, radius * 2, radius * 2);
        }
    }

    /**
     * 干扰曲线
     */
    private void drawInterfere(Graphics2D g) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        g.setStroke(new BasicStroke(1.2F, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        for (int i = 0; i < Math.max(0, interfereCount); i++) {
            Color color = PALETTE[random.nextInt(PALETTE.length)];
            g.setColor(new Color(color.getRed(), color.getGreen(), color.getBlue(), 70));
            int x1 = random.nextInt(width);
            int y1 = random.nextInt(height);
            int x2 = random.nextInt(width);
            int y2 = random.nextInt(height);
            int ctrlX = random.nextInt(width);
            int ctrlY = random.nextInt(height);
            g.draw(new QuadCurve2D.Float(x1, y1, ctrlX, ctrlY, x2, y2));
        }
    }

    /**
     * 逐字绘制粗体彩色字符，带轻微旋转与上下抖动
     */
    private void drawText(Graphics2D g, String code) {
        String text = code.replaceAll("\\s+", "");
        if (text.isEmpty()) {
            return;
        }
        Font baseFont = font != null ? font : new Font("SansSerif", Font.BOLD, 28);
        Font boldFont = baseFont.deriveFont(Font.BOLD, baseFont.getSize2D());
        g.setFont(boldFont);
        FontMetrics metrics = g.getFontMetrics();

        int count = text.length();
        float cellWidth = (float) width / count;
        int baseline = (height - metrics.getHeight()) / 2 + metrics.getAscent();
        ThreadLocalRandom random = ThreadLocalRandom.current();
        int lastColor = -1;

        for (int i = 0; i < count; i++) {
            char ch = text.charAt(i);
            if (Character.isWhitespace(ch)) {
                continue;
            }
            int colorIndex = random.nextInt(PALETTE.length);
            if (colorIndex == lastColor) {
                colorIndex = (colorIndex + 1) % PALETTE.length;
            }
            lastColor = colorIndex;
            g.setColor(PALETTE[colorIndex]);

            double centerX = cellWidth * (i + 0.5);
            double centerY = baseline - metrics.getAscent() / 2.0;
            double offsetY = random.nextDouble(-2, 2);
            double angle = Math.toRadians(random.nextDouble(-10, 10));

            AffineTransform oldTransform = g.getTransform();
            g.rotate(angle, centerX, centerY);
            float x = (float) (centerX - metrics.charWidth(ch) / 2.0);
            g.drawString(String.valueOf(ch), x, (float) (baseline + offsetY));
            g.setTransform(oldTransform);
        }
    }
}
