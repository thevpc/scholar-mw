package net.thevpc.ntexup.extension.rf;

import net.thevpc.ntexup.api.document.elem2d.NTxBounds2D;
import net.thevpc.ntexup.api.engine.NTxCompiledDocument;
import net.thevpc.ntexup.api.engine.NTxEngine;
import net.thevpc.ntexup.api.renderer.NTxDocumentStreamRendererConfig;
import net.thevpc.ntexup.engine.impl.DefaultNTxEngine;
import net.thevpc.ntexup.engine.impl.NTxCompiledDocumentImpl;
import net.thevpc.ntexup.engine.renderer.dump.DumpDocumentRenderer;
import net.thevpc.nuts.Nuts;
import net.thevpc.nuts.elem.NElement;
import net.thevpc.nuts.io.NPath;
import org.junit.Test;

import java.io.File;
import java.io.FileWriter;

import static org.junit.Assert.assertTrue;

public class ChartRenderTest {

    private static NTxCompiledDocument load(String deck) throws Exception {
        return load(new DefaultNTxEngine(), deck);
    }

    private static NTxCompiledDocument load(NTxEngine e, String deck) throws Exception {
        Nuts.openWorkspace().share();
        File f = File.createTempFile("rf-deck-", ".ntx");
        f.deleteOnExit();
        try (FileWriter w = new FileWriter(f)) {
            w.write(deck);
        }
        NTxCompiledDocument doc = e.loadDocument(NPath.of(f.toPath()));
        assertTrue("document should load: " + f, ((NTxCompiledDocumentImpl) doc).isSuccessfullyLoaded());
        return doc;
    }

    @Test
    public void basicChartRendersAndDumpsModel() throws Exception {
        Nuts.openWorkspace().share();
        NTxEngine engine = new DefaultNTxEngine();
        NTxCompiledDocument doc = load(engine,
                "page {\n"
                + "  smith-chart(name:\"chart\", size:(25,25), z0:50, mode:\"z\", grid:\"standard\",\n"
                + "      labels:true, outer-scales:\"wtg,wtl\") {\n"
                + "    smith-point(zn:\"2+j1\", label:\"Z_L\", name:\"ZL\")\n"
                + "    smith-line-move(from:\"ZL\", d:0.152, toward:\"generator\", name:\"YIN\")\n"
                + "  }\n"
                + "}\n");
        NTxDocumentStreamRendererConfig cfg = new NTxDocumentStreamRendererConfig()
                .setPageWidth(1280).setPageHeight(1280).setDpi(72);
        NElement dump = new DumpDocumentRenderer(engine, cfg).renderDump(doc);
        String text = dump.toString();
        try (FileWriter w = new FileWriter("target/chart-basic.tson")) {
            w.write(text);
        }
        assertTrue("dump should contain the chart model: " + text.substring(0, Math.min(2000, text.length())),
                text.contains("smith-chart"));
        assertTrue("dump should contain the load point", text.contains("ZL") || text.contains("points"));
        java.awt.image.BufferedImage img = engine.renderImage(doc.page(0).get(),
                new net.thevpc.ntexup.api.renderer.NTxNodeRendererConfig(1280, 1280)
                        .withAnimate(false).withPrint(true));
        javax.imageio.ImageIO.write(img, "png", new File("target/chart-basic.png"));
    }

    @Test
    public void zoomRendersAndDumps() throws Exception {
        Nuts.openWorkspace().share();
        NTxEngine engine = new DefaultNTxEngine();
        NTxCompiledDocument doc = load(engine,
                "page { smith-chart(size:(100,100), mode:\"z\") {\n"
                + "  smith-point(zn:\"2+j1\", name:\"ZL\")\n"
                + "  smith-zoom(center:(0,0), radius:0.3)\n"
                + "} }\n");
        NTxDocumentStreamRendererConfig cfg = new NTxDocumentStreamRendererConfig()
                .setPageWidth(640).setPageHeight(640).setDpi(72);
        String text = new DumpDocumentRenderer(engine, cfg).renderDump(doc).toString();
        assertTrue("zoom payload", text.contains("smith-zoom"));
        java.awt.image.BufferedImage img = engine.renderImage(doc.page(0).get(),
                new net.thevpc.ntexup.api.renderer.NTxNodeRendererConfig(640, 640)
                        .withAnimate(false).withPrint(true));
        javax.imageio.ImageIO.write(img, "png", new File("target/chart-zoom.png"));
    }

    @Test
    public void geometryReferenceValues() {        NTxBounds2D b = NTxBounds2D.ofWidth(0, 0, 300, 300);
        net.thevpc.ntexup.extension.rf.chart.SmithTransform t =
                net.thevpc.ntexup.extension.rf.chart.SmithTransform.of(b, 0, 1.0);
        net.thevpc.ntexup.extension.rf.chart.SmithTransform.ScreenPoint p0 =
                t.toLocal(new net.thevpc.ntexup.extension.rf.math.Complex(0, 0));
        net.thevpc.ntexup.extension.rf.chart.SmithTransform.ScreenPoint p1 =
                t.toLocal(new net.thevpc.ntexup.extension.rf.math.Complex(1, 0));
        net.thevpc.ntexup.extension.rf.chart.SmithTransform.ScreenPoint pm1 =
                t.toLocal(new net.thevpc.ntexup.extension.rf.math.Complex(-1, 0));
        assertTrue(Math.abs(p0.x() - 150) < 1e-9 && Math.abs(p0.y() - 150) < 1e-9);
        assertTrue(Math.abs(p1.x() - 300) < 1e-9);
        assertTrue(Math.abs(pm1.x()) < 1e-9);
    }
}
