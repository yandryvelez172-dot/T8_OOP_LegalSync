package ec.edu.espe.legalsync.view;

import java.awt.AlphaComposite;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsConfiguration;
import java.awt.GraphicsDevice;
import java.awt.GraphicsEnvironment;
import java.awt.LinearGradientPaint;
import java.awt.MultipleGradientPaint;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.geom.AffineTransform;
import java.awt.geom.Point2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.swing.BorderFactory;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.Timer;

/**
 * Corporate undecorated NetBeans JFrame Splash Screen for LegalSync. Executes
 * real staged startup initialization via {@link SwingWorker} (theme/resources,
 * strict MongoDB Atlas cloud connection via {@link GuiStorageSession#connectToAtlas}
 * with interactive configuration via {@link DlgMongoConfig} on failure,
 * user/data loading, and login preparation), renders a smooth ~30 fps Java2D
 * animated canvas (logo fade/scale ease-out, subtle golden radial halo,
 * {@code SrcAtop} diagonal shimmer, sleek rounded gold progress bar with
 * continuous gleam, and animated ellipsis), and transitions atomically once to
 * {@link FrmLogin}.
 *
 * @author CodeLex Team, ESPE
 */
public class LegalSyncSplashScreen extends javax.swing.JFrame {

    private static final long serialVersionUID = 1L;

    private static final int ANIMATION_FPS_DELAY_MS = 33; // ~30 fps
    private static final long MIN_VISIBLE_MILLIS = 1_200L;
    private static final long LOGO_INTRO_DURATION_MS = 500L;
    private static final long GLOW_PERIOD_MS = 3_000L;
    private static final long SHIMMER_PERIOD_MS = 2_000L;
    private static final long SHIMMER_SWEEP_MS = 1_100L;
    private static final long BAR_GLEAM_PERIOD_MS = 1_500L;
    private static final long ELLIPSIS_STEP_MS = 380L;
    private static final long FADE_OUT_DURATION_MS = 220L;

    private static final int STAGE_RESOURCES = 1;
    private static final int STAGE_ATLAS = GuiStorageSession.STAGE_CONNECTING_ATLAS;
    private static final int STAGE_DATA = GuiStorageSession.STAGE_LOADING_DATA;
    private static final int STAGE_READY = 4;

    private static final Color BAR_TRACK_COLOR = new Color(0x26, 0x26, 0x29);
    private static final Color BAR_FILL_GOLD = new Color(0xD4, 0xAF, 0x37);
    private static final Color BAR_FILL_LIGHT = new Color(0xE8, 0xCA, 0x6B);
    private static final Color SHIMMER_WARM_WHITE = new Color(0xFF, 0xF3, 0xC4);

    private final Path startupBaseDir;
    private final AtomicBoolean startupLaunched = new AtomicBoolean(false);
    private final AtomicBoolean fadeOutStarted = new AtomicBoolean(false);
    private final AtomicBoolean loginTransitioned = new AtomicBoolean(false);

    private AnimatedSplashPanel animatedPanel;
    private Timer animationTimer;
    private SwingWorker<GuiStorageSession, StageUpdate> startupWorker;
    private GuiStorageSession resolvedSession;

    private long splashStartNanos = 0L;
    private long atlasStageStartNanos = 0L;
    private long fadeOutStartNanos = 0L;

    private int currentStage = STAGE_RESOURCES;
    private String currentStageLabel = "Cargando recursos y tema";
    private float targetProgress = 0.12f;
    private float displayedProgress = 0.0f;
    private boolean workerCompleted = false;
    private boolean connectionPaused = false;

    private record StageUpdate(int stageCode, String label, float targetProgress) {
    }

    public LegalSyncSplashScreen() {
        this((Path) null);
    }

    public LegalSyncSplashScreen(Path baseDirectory) {
        SwingTheme.installLookAndFeel();
        this.startupBaseDir = GuiStorageSession.resolveDefaultBaseDirectory(
                baseDirectory != null ? new String[]{baseDirectory.toString()} : null);
        initComponents();
        configureSplashAppearance();
    }

    private void configureSplashAppearance() {
        SwingTheme.applyWindowIcon(this);
        Dimension formSize = pnlSplashRoot.getPreferredSize();
        if (formSize == null || formSize.width < 520 || formSize.height < 360) {
            formSize = new Dimension(620, 396);
        }

        Color logoBg = SwingTheme.getLogoBackgroundColor(startupBaseDir);
        BufferedImage transparentLogo = SwingTheme.loadTransparentLogoImage(startupBaseDir, 240, 210);

        animatedPanel = new AnimatedSplashPanel(logoBg, transparentLogo);
        animatedPanel.setPreferredSize(formSize);
        animatedPanel.setBorder(BorderFactory.createLineBorder(SwingTheme.GOLD_ACCENT, 1));

        getContentPane().removeAll();
        getContentPane().setLayout(new BorderLayout());
        getContentPane().add(animatedPanel, BorderLayout.CENTER);
        pack();
        setLocationRelativeTo(null);

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowOpened(WindowEvent e) {
                startAnimatedStartupOnce();
            }

            @Override
            public void windowClosing(WindowEvent e) {
                stopAnimationTimer();
            }

            @Override
            public void windowClosed(WindowEvent e) {
                stopAnimationTimer();
            }
        });
    }

    private void startAnimatedStartupOnce() {
        if (!startupLaunched.compareAndSet(false, true)) {
            return;
        }
        splashStartNanos = System.nanoTime();
        currentStage = STAGE_RESOURCES;
        currentStageLabel = "Cargando recursos y tema";
        targetProgress = 0.18f;
        displayedProgress = 0.02f;

        animationTimer = new Timer(ANIMATION_FPS_DELAY_MS, evt -> onAnimationTick());
        animationTimer.setCoalesce(true);
        animationTimer.start();

        launchAtlasConnectionWorker();
    }

    private void launchAtlasConnectionWorker() {
        connectionPaused = false;
        workerCompleted = false;
        resolvedSession = null;
        atlasStageStartNanos = 0L;

        startupWorker = new SwingWorker<>() {
            @Override
            protected GuiStorageSession doInBackground() throws Exception {
                publish(new StageUpdate(STAGE_RESOURCES, "Cargando recursos y tema", 0.22f));
                // Warm up cached theme and login logo assets off-EDT
                SwingTheme.getLogoBackgroundColor(startupBaseDir);
                SwingTheme.loadTransparentLogoImage(startupBaseDir, 240, 210);
                SwingTheme.loadCroppedLogoIcon(startupBaseDir, 265, 290);

                publish(new StageUpdate(STAGE_ATLAS, "Conectando con MongoDB Atlas", 0.30f));

                GuiStorageSession session = GuiStorageSession.connectToAtlas(
                        startupBaseDir,
                        (stageCode, message) -> {
                            if (stageCode == GuiStorageSession.STAGE_LOADING_DATA) {
                                publish(new StageUpdate(STAGE_DATA, "Cargando usuarios y datos", 0.90f));
                            }
                        }
                );

                if (session == null || !session.isCloudConnected() || !session.isInitialized()) {
                    throw new IllegalStateException("No se pudo establecer conexión verificada con MongoDB Atlas.");
                }

                publish(new StageUpdate(STAGE_READY, "Preparando inicio de sesión", 1.00f));
                return session;
            }

            @Override
            protected void process(List<StageUpdate> chunks) {
                if (chunks == null || chunks.isEmpty()) {
                    return;
                }
                StageUpdate latest = chunks.get(chunks.size() - 1);
                currentStage = latest.stageCode();
                currentStageLabel = latest.label();
                if (currentStage == STAGE_ATLAS && atlasStageStartNanos == 0L) {
                    atlasStageStartNanos = System.nanoTime();
                }
                if (latest.targetProgress() > targetProgress) {
                    targetProgress = latest.targetProgress();
                }
            }

            @Override
            protected void done() {
                try {
                    GuiStorageSession session = get();
                    if (session == null || !session.isCloudConnected() || !session.isInitialized()) {
                        handleAtlasConnectionFailure("No se pudo verificar la conexión activa con MongoDB Atlas.");
                        return;
                    }
                    resolvedSession = session;
                    currentStage = STAGE_READY;
                    currentStageLabel = "Preparando inicio de sesión";
                    targetProgress = 1.0f;
                    workerCompleted = true;
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    handleAtlasConnectionFailure("La conexión con MongoDB Atlas fue interrumpida.");
                } catch (ExecutionException ex) {
                    Throwable cause = (ex.getCause() != null) ? ex.getCause() : ex;
                    handleAtlasConnectionFailure(cause.getMessage());
                } catch (Exception ex) {
                    handleAtlasConnectionFailure(ex.getMessage());
                }
            }
        };
        startupWorker.execute();
    }

    private void handleAtlasConnectionFailure(String detail) {
        connectionPaused = true;
        workerCompleted = false;
        resolvedSession = null;

        String reason = (detail != null && !detail.isBlank())
                ? detail.trim()
                : "No se pudo establecer comunicación con el servidor de MongoDB Atlas.";

        Object[] options = {"Configurar MongoDB...", "Reintentar", "Salir"};
        while (true) {
            int choice = JOptionPane.showOptionDialog(
                    this,
                    "No se pudo conectar con MongoDB Atlas.\n"
                    + "LegalSync requiere conexión activa a la base de datos en la nube para iniciar.\n\n"
                    + "Detalle: " + reason,
                    "Error de conexión con MongoDB Atlas",
                    JOptionPane.DEFAULT_OPTION,
                    JOptionPane.ERROR_MESSAGE,
                    null,
                    options,
                    options[0]
            );

            if (choice == 0) {
                if (DlgMongoConfig.showDialog(this)) {
                    restartAtlasConnectionAttempt();
                    return;
                }
                continue;
            }
            if (choice == 1) {
                restartAtlasConnectionAttempt();
                return;
            }

            stopAnimationTimer();
            dispose();
            System.exit(0);
            return;
        }
    }

    private void restartAtlasConnectionAttempt() {
        currentStage = STAGE_ATLAS;
        currentStageLabel = "Conectando con MongoDB Atlas";
        targetProgress = 0.30f;
        displayedProgress = Math.min(displayedProgress, 0.30f);
        if (animationTimer != null && !animationTimer.isRunning()) {
            animationTimer.start();
        }
        launchAtlasConnectionWorker();
    }

    private void onAnimationTick() {
        long now = System.nanoTime();
        long elapsedMs = (now - splashStartNanos) / 1_000_000L;

        if (connectionPaused) {
            if (animatedPanel != null) {
                animatedPanel.updateAnimationFrame(elapsedMs, displayedProgress, currentStageLabel);
                animatedPanel.repaint();
            }
            return;
        }

        // While awaiting Atlas connection, progressively creep target up to ~85% without canceling
        if (!workerCompleted && currentStage == STAGE_ATLAS) {
            if (atlasStageStartNanos == 0L) {
                atlasStageStartNanos = now;
            }
            double waitSeconds = (now - atlasStageStartNanos) / 1_000_000_000.0;
            float creepTarget = (float) (0.30 + 0.55 * (1.0 - Math.exp(-waitSeconds / 2.6)));
            creepTarget = Math.min(0.85f, creepTarget);
            if (creepTarget > targetProgress) {
                targetProgress = creepTarget;
            }
        }

        // Smooth interpolation toward stage target
        float effectiveTarget = targetProgress;
        if (!workerCompleted) {
            effectiveTarget = Math.min(0.94f, targetProgress);
        } else if (elapsedMs < MIN_VISIBLE_MILLIS) {
            float timeRatio = Math.min(1.0f, (float) elapsedMs / (float) MIN_VISIBLE_MILLIS);
            effectiveTarget = Math.max(displayedProgress, Math.min(0.96f, 0.25f + 0.72f * timeRatio));
        }

        float delta = effectiveTarget - displayedProgress;
        if (delta > 0.0005f) {
            float step = Math.max(0.008f, delta * 0.16f);
            displayedProgress = Math.min(effectiveTarget, displayedProgress + step);
        } else if (workerCompleted && elapsedMs >= MIN_VISIBLE_MILLIS) {
            displayedProgress = 1.0f;
        }

        // Handle fade-out transition only when Atlas connected successfully and minimum display time elapsed
        if (fadeOutStarted.get()) {
            long fadeElapsedMs = (now - fadeOutStartNanos) / 1_000_000L;
            float opacity = Math.max(0.0f, 1.0f - ((float) fadeElapsedMs / (float) FADE_OUT_DURATION_MS));
            applyWindowOpacitySafely(opacity);
            if (opacity <= 0.02f) {
                completeTransitionToLoginOnce();
                return;
            }
        } else if (workerCompleted
                && resolvedSession != null
                && resolvedSession.isCloudConnected()
                && elapsedMs >= MIN_VISIBLE_MILLIS
                && displayedProgress >= 0.992f) {
            displayedProgress = 1.0f;
            beginClosingTransition();
        }

        if (animatedPanel != null) {
            animatedPanel.updateAnimationFrame(elapsedMs, displayedProgress, currentStageLabel);
            animatedPanel.repaint();
        }
    }

    private void beginClosingTransition() {
        if (!fadeOutStarted.compareAndSet(false, true)) {
            return;
        }
        if (canUseWindowFadeOut()) {
            fadeOutStartNanos = System.nanoTime();
        } else {
            completeTransitionToLoginOnce();
        }
    }

    private boolean canUseWindowFadeOut() {
        if (!isUndecorated()) {
            return false;
        }
        try {
            GraphicsConfiguration gc = getGraphicsConfiguration();
            GraphicsDevice gd = (gc != null)
                    ? gc.getDevice()
                    : GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice();
            return gd != null && gd.isWindowTranslucencySupported(GraphicsDevice.WindowTranslucency.TRANSLUCENT);
        } catch (Exception ignored) {
            return false;
        }
    }

    private void applyWindowOpacitySafely(float opacity) {
        try {
            setOpacity(Math.max(0.0f, Math.min(1.0f, opacity)));
        } catch (Exception ignored) {
            completeTransitionToLoginOnce();
        }
    }

    private void completeTransitionToLoginOnce() {
        if (resolvedSession == null || !resolvedSession.isCloudConnected() || !resolvedSession.isInitialized()) {
            return;
        }
        if (!loginTransitioned.compareAndSet(false, true)) {
            return;
        }
        stopAnimationTimer();

        FrmLogin loginFrame = new FrmLogin(resolvedSession);
        loginFrame.setVisible(true);
        dispose();
    }

    private void stopAnimationTimer() {
        if (animationTimer != null && animationTimer.isRunning()) {
            animationTimer.stop();
        }
    }

    /**
     * Custom double-buffered Java2D splash canvas rendering the pre-cached
     * transparent logo layer with ease-out entrance, soft golden ambient halo,
     * {@code SrcAtop} diagonal shimmer, thin rounded gold progress bar with
     * continuous gleam, and animated ellipsis stage label.
     */
    private static final class AnimatedSplashPanel extends JPanel {

        private static final long serialVersionUID = 1L;

        private static final Font FONT_FALLBACK_LOGO = new Font("Serif", Font.BOLD, 20);
        private static final Font FONT_TITLE = new Font("SansSerif", Font.BOLD, 22);
        private static final Font FONT_SUBTITLE = new Font("SansSerif", Font.PLAIN, 13);
        private static final Font FONT_STATUS = new Font("SansSerif", Font.PLAIN, 12);
        private static final Font FONT_FOOTER = new Font("SansSerif", Font.PLAIN, 11);

        private final Color backgroundColor;
        private final BufferedImage transparentLogo;
        private final BufferedImage logoCompositeBuffer;

        private long elapsedMillis = 0L;
        private float progress = 0.0f;
        private String stageLabel = "Cargando recursos y tema";

        private AnimatedSplashPanel(Color backgroundColor, BufferedImage transparentLogo) {
            this.backgroundColor = (backgroundColor != null) ? backgroundColor : SwingTheme.BG_HEADER;
            this.transparentLogo = transparentLogo;
            this.logoCompositeBuffer = (transparentLogo != null)
                    ? new BufferedImage(
                            transparentLogo.getWidth(),
                            transparentLogo.getHeight(),
                            BufferedImage.TYPE_INT_ARGB)
                    : null;
            setOpaque(true);
            setDoubleBuffered(true);
            setBackground(this.backgroundColor);
        }

        private void updateAnimationFrame(long elapsedMillis, float progress, String stageLabel) {
            this.elapsedMillis = Math.max(0L, elapsedMillis);
            this.progress = Math.max(0.0f, Math.min(1.0f, progress));
            if (stageLabel != null && !stageLabel.isBlank()) {
                this.stageLabel = stageLabel;
            }
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

                int width = getWidth();
                int height = getHeight();

                g2.setColor(backgroundColor);
                g2.fillRect(0, 0, width, height);

                float introT = Math.min(1.0f, (float) elapsedMillis / (float) LOGO_INTRO_DURATION_MS);
                float easeOut = 1.0f - (float) Math.pow(1.0 - introT, 3);
                float logoAlpha = easeOut;
                float logoScale = 0.96f + (0.04f * easeOut);

                int logoAreaTop = 24;
                int logoAreaHeight = 208;
                float logoCenterX = width / 2.0f;
                float logoCenterY = logoAreaTop + (logoAreaHeight / 2.0f);

                paintAmbientGoldenGlow(g2, logoCenterX, logoCenterY, logoAlpha);
                paintAnimatedLogo(g2, logoCenterX, logoCenterY, logoAlpha, logoScale);

                // Brand title and subtitle
                int titleBaselineY = logoAreaTop + logoAreaHeight + 24;
                paintCenteredText(g2, "LegalSync", FONT_TITLE, SwingTheme.TEXT_PRIMARY, width, titleBaselineY);

                int subtitleBaselineY = titleBaselineY + 22;
                paintCenteredText(
                        g2,
                        "Sistema de Gestión de Expedientes, Facturación y Agenda",
                        FONT_SUBTITLE,
                        SwingTheme.TEXT_SECONDARY,
                        width,
                        subtitleBaselineY
                );

                // Sleek rounded gold progress bar (7 px high, no percentage label)
                int barMarginX = 64;
                int barWidth = Math.max(200, width - (barMarginX * 2));
                int barHeight = 7;
                int barY = subtitleBaselineY + 26;
                paintStylizedProgressBar(g2, barMarginX, barY, barWidth, barHeight);

                // Stage label with animated ellipsis
                int dotCount = (int) ((elapsedMillis / ELLIPSIS_STEP_MS) % 3L) + 1;
                String dots = ".".repeat(dotCount);
                int statusBaselineY = barY + barHeight + 24;
                paintCenteredStageWithEllipsis(g2, stageLabel, dots, width, statusBaselineY);

                // Institutional footer
                int footerBaselineY = height - 18;
                paintCenteredText(
                        g2,
                        "Estudio Jurídico Torres Jiménez & Asociados",
                        FONT_FOOTER,
                        SwingTheme.TEXT_SECONDARY,
                        width,
                        footerBaselineY
                );
            } finally {
                g2.dispose();
            }
        }

        private void paintAmbientGoldenGlow(Graphics2D g2, float cx, float cy, float introAlpha) {
            if (introAlpha <= 0.005f) {
                return;
            }
            double phase = (2.0 * Math.PI * (elapsedMillis % GLOW_PERIOD_MS)) / GLOW_PERIOD_MS;
            double oscillation = 0.5 + 0.5 * Math.sin(phase - (Math.PI / 2.0));
            float peakAlpha = (float) ((0.065 + 0.085 * oscillation) * introAlpha);
            int centerAlpha = Math.max(0, Math.min(255, Math.round(peakAlpha * 255.0f)));
            int midAlpha = Math.max(0, Math.min(255, Math.round(peakAlpha * 95.0f)));

            float radius = (transparentLogo != null)
                    ? Math.max(transparentLogo.getWidth(), transparentLogo.getHeight()) * 0.72f
                    : 135.0f;

            RadialGradientPaint glow = new RadialGradientPaint(
                    new Point2D.Float(cx, cy),
                    radius,
                    new float[]{0.0f, 0.52f, 1.0f},
                    new Color[]{
                        new Color(0xD6, 0xBC, 0x6E, centerAlpha),
                        new Color(0xD4, 0xAF, 0x37, midAlpha),
                        new Color(0xD6, 0xBC, 0x6E, 0)
                    },
                    MultipleGradientPaint.CycleMethod.NO_CYCLE
            );
            g2.setPaint(glow);
            g2.fillOval(
                    Math.round(cx - radius),
                    Math.round(cy - radius),
                    Math.round(radius * 2.0f),
                    Math.round(radius * 2.0f)
            );
        }

        private void paintAnimatedLogo(Graphics2D g2, float cx, float cy, float alpha, float scale) {
            if (alpha <= 0.005f) {
                return;
            }
            if (transparentLogo == null || logoCompositeBuffer == null) {
                Graphics2D tg = (Graphics2D) g2.create();
                try {
                    tg.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha));
                    paintCenteredText(
                            tg,
                            "TORRES JIMÉNEZ & ASOCIADOS",
                            FONT_FALLBACK_LOGO,
                            SwingTheme.GOLD_ACCENT,
                            getWidth(),
                            Math.round(cy + 6)
                    );
                } finally {
                    tg.dispose();
                }
                return;
            }

            int logoW = transparentLogo.getWidth();
            int logoH = transparentLogo.getHeight();

            // Compose cached transparent logo + diagonal SrcAtop warm-white shimmer
            Graphics2D bg = logoCompositeBuffer.createGraphics();
            try {
                bg.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                bg.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
                bg.setComposite(AlphaComposite.Clear);
                bg.fillRect(0, 0, logoW, logoH);

                bg.setComposite(AlphaComposite.SrcOver);
                bg.drawImage(transparentLogo, 0, 0, null);

                long cyclePos = elapsedMillis % SHIMMER_PERIOD_MS;
                if (cyclePos <= SHIMMER_SWEEP_MS) {
                    float sweepT = (float) cyclePos / (float) SHIMMER_SWEEP_MS;
                    // Smooth ease-in-out sweep across the logo diagonally left-to-right
                    float smoothSweep = sweepT * sweepT * (3.0f - 2.0f * sweepT);
                    float diagSpan = logoW + logoH;
                    float bandHalfWidth = Math.max(26.0f, logoW * 0.20f);
                    float travel = -bandHalfWidth + smoothSweep * (diagSpan + bandHalfWidth * 2.0f);

                    float x1 = travel - bandHalfWidth;
                    float y1 = 0.0f;
                    float x2 = travel + bandHalfWidth;
                    float y2 = bandHalfWidth * 0.72f;

                    LinearGradientPaint shimmerPaint = new LinearGradientPaint(
                            new Point2D.Float(x1, y1),
                            new Point2D.Float(x2, y2),
                            new float[]{0.0f, 0.5f, 1.0f},
                            new Color[]{
                                new Color(SHIMMER_WARM_WHITE.getRed(), SHIMMER_WARM_WHITE.getGreen(),
                                        SHIMMER_WARM_WHITE.getBlue(), 0),
                                new Color(SHIMMER_WARM_WHITE.getRed(), SHIMMER_WARM_WHITE.getGreen(),
                                        SHIMMER_WARM_WHITE.getBlue(), 76),
                                new Color(SHIMMER_WARM_WHITE.getRed(), SHIMMER_WARM_WHITE.getGreen(),
                                        SHIMMER_WARM_WHITE.getBlue(), 0)
                            },
                            MultipleGradientPaint.CycleMethod.NO_CYCLE
                    );

                    bg.setComposite(AlphaComposite.SrcAtop);
                    bg.setPaint(shimmerPaint);
                    bg.fillRect(0, 0, logoW, logoH);
                }
            } finally {
                bg.dispose();
            }

            Graphics2D lg = (Graphics2D) g2.create();
            try {
                lg.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha));
                AffineTransform at = new AffineTransform();
                at.translate(cx, cy);
                at.scale(scale, scale);
                at.translate(-logoW / 2.0, -logoH / 2.0);
                lg.drawImage(logoCompositeBuffer, at, null);
            } finally {
                lg.dispose();
            }
        }

        private void paintStylizedProgressBar(Graphics2D g2, int x, int y, int width, int height) {
            float arc = height;
            Shape track = new RoundRectangle2D.Float(x, y, width, height, arc, arc);

            // Track (#262629)
            g2.setColor(BAR_TRACK_COLOR);
            g2.fill(track);

            float fillWidth = Math.max(0.0f, Math.min(width, width * progress));
            if (fillWidth >= 2.0f) {
                Shape fillShape = new RoundRectangle2D.Float(x, y, fillWidth, height, arc, arc);
                LinearGradientPaint goldFill = new LinearGradientPaint(
                        x, y, x + width, y,
                        new float[]{0.0f, 0.7f, 1.0f},
                        new Color[]{BAR_FILL_GOLD, BAR_FILL_GOLD, BAR_FILL_LIGHT}
                );
                g2.setPaint(goldFill);
                g2.fill(fillShape);

                // Continuous soft gleam traveling along the filled bar while loading
                Shape prevClip = g2.getClip();
                g2.clip(fillShape);
                float gleamT = (float) (elapsedMillis % BAR_GLEAM_PERIOD_MS) / (float) BAR_GLEAM_PERIOD_MS;
                float gleamWidth = Math.max(46.0f, width * 0.22f);
                float gleamStart = x - gleamWidth + gleamT * (width + gleamWidth * 2.0f);
                LinearGradientPaint barGleam = new LinearGradientPaint(
                        gleamStart, y, gleamStart + gleamWidth, y,
                        new float[]{0.0f, 0.5f, 1.0f},
                        new Color[]{
                            new Color(0xFF, 0xF3, 0xC4, 0),
                            new Color(0xFF, 0xF3, 0xC4, 120),
                            new Color(0xFF, 0xF3, 0xC4, 0)
                        },
                        MultipleGradientPaint.CycleMethod.NO_CYCLE
                );
                g2.setPaint(barGleam);
                g2.fillRect(Math.round(gleamStart), y, Math.round(gleamWidth), height);
                g2.setClip(prevClip);
            }
        }

        private void paintCenteredText(Graphics2D g2, String text, Font font, Color color, int panelWidth, int y) {
            g2.setFont(font);
            g2.setColor(color);
            FontMetrics fm = g2.getFontMetrics();
            int x = (panelWidth - fm.stringWidth(text)) / 2;
            g2.drawString(text, x, y);
        }

        private void paintCenteredStageWithEllipsis(Graphics2D g2, String baseText, String dots, int panelWidth, int y) {
            g2.setFont(FONT_STATUS);
            g2.setColor(SwingTheme.TEXT_SECONDARY);
            FontMetrics fm = g2.getFontMetrics();
            // Center based on full "..." width so base text stays steady without jitter
            int fullWidth = fm.stringWidth(baseText + "...");
            int x = (panelWidth - fullWidth) / 2;
            g2.drawString(baseText + dots, x, y);
        }
    }

    /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
     */
    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        pnlSplashRoot = new javax.swing.JPanel();
        lblLogo = new javax.swing.JLabel();
        lblTitle = new javax.swing.JLabel();
        lblSubtitle = new javax.swing.JLabel();
        prgLoading = new javax.swing.JProgressBar();
        lblStatus = new javax.swing.JLabel();
        lblVersionFooter = new javax.swing.JLabel();

        setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);
        setTitle("LegalSync — Sistema de Gestión Jurídica");
        setUndecorated(true);
        setResizable(false);

        pnlSplashRoot.setBackground(new java.awt.Color(35, 35, 35));
        pnlSplashRoot.setBorder(javax.swing.BorderFactory.createLineBorder(new java.awt.Color(214, 188, 110)));

        lblLogo.setFont(new java.awt.Font("Serif", 1, 22)); // NOI18N
        lblLogo.setForeground(new java.awt.Color(214, 188, 110));
        lblLogo.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
        lblLogo.setText("TORRES JIMÉNEZ & ASOCIADOS");

        lblTitle.setFont(new java.awt.Font("SansSerif", 1, 22)); // NOI18N
        lblTitle.setForeground(new java.awt.Color(237, 237, 237));
        lblTitle.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
        lblTitle.setText("LegalSync");

        lblSubtitle.setFont(new java.awt.Font("SansSerif", 0, 13)); // NOI18N
        lblSubtitle.setForeground(new java.awt.Color(154, 154, 162));
        lblSubtitle.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
        lblSubtitle.setText("Sistema de Gestión de Expedientes, Facturación y Agenda");

        prgLoading.setFont(new java.awt.Font("SansSerif", 1, 12)); // NOI18N
        prgLoading.setForeground(new java.awt.Color(214, 188, 110));
        prgLoading.setStringPainted(true);

        lblStatus.setFont(new java.awt.Font("SansSerif", 0, 12)); // NOI18N
        lblStatus.setForeground(new java.awt.Color(154, 154, 162));
        lblStatus.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
        lblStatus.setText("Inicializando sistema...");

        lblVersionFooter.setFont(new java.awt.Font("SansSerif", 0, 11)); // NOI18N
        lblVersionFooter.setForeground(new java.awt.Color(154, 154, 162));
        lblVersionFooter.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
        lblVersionFooter.setText("Estudio Jurídico Torres Jiménez & Asociados");

        javax.swing.GroupLayout pnlSplashRootLayout = new javax.swing.GroupLayout(pnlSplashRoot);
        pnlSplashRoot.setLayout(pnlSplashRootLayout);
        pnlSplashRootLayout.setHorizontalGroup(
            pnlSplashRootLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlSplashRootLayout.createSequentialGroup()
                .addGap(36, 36, 36)
                .addGroup(pnlSplashRootLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(lblLogo, javax.swing.GroupLayout.DEFAULT_SIZE, 548, Short.MAX_VALUE)
                    .addComponent(lblTitle, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(lblSubtitle, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(prgLoading, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(lblStatus, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(lblVersionFooter, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                .addGap(36, 36, 36))
        );
        pnlSplashRootLayout.setVerticalGroup(
            pnlSplashRootLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlSplashRootLayout.createSequentialGroup()
                .addGap(24, 24, 24)
                .addComponent(lblLogo, javax.swing.GroupLayout.PREFERRED_SIZE, 210, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(12, 12, 12)
                .addComponent(lblTitle)
                .addGap(6, 6, 6)
                .addComponent(lblSubtitle)
                .addGap(22, 22, 22)
                .addComponent(prgLoading, javax.swing.GroupLayout.PREFERRED_SIZE, 22, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(10, 10, 10)
                .addComponent(lblStatus)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, 18, Short.MAX_VALUE)
                .addComponent(lblVersionFooter)
                .addGap(16, 16, 16))
        );

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(getContentPane());
        getContentPane().setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(pnlSplashRoot, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(pnlSplashRoot, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
        );

        pack();
        setLocationRelativeTo(null);
    }// </editor-fold>//GEN-END:initComponents

    public static void main(String[] args) {
        SwingTheme.installLookAndFeel();
        Path resolvedBase = GuiStorageSession.resolveDefaultBaseDirectory(args);
        SwingUtilities.invokeLater(() -> {
            LegalSyncSplashScreen splash = new LegalSyncSplashScreen(resolvedBase);
            splash.setVisible(true);
        });
    }

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JLabel lblLogo;
    private javax.swing.JLabel lblStatus;
    private javax.swing.JLabel lblSubtitle;
    private javax.swing.JLabel lblTitle;
    private javax.swing.JLabel lblVersionFooter;
    private javax.swing.JPanel pnlSplashRoot;
    private javax.swing.JProgressBar prgLoading;
    // End of variables declaration//GEN-END:variables
}
