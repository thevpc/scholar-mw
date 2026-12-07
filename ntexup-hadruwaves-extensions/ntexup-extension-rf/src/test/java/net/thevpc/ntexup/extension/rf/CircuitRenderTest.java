package net.thevpc.ntexup.extension.rf;

import net.thevpc.ntexup.api.engine.NTxCompiledDocument;
import net.thevpc.ntexup.api.engine.NTxEngine;
import net.thevpc.ntexup.api.renderer.NTxDocumentStreamRendererConfig;
import net.thevpc.ntexup.api.renderer.NTxNodeRendererConfig;
import net.thevpc.ntexup.engine.impl.DefaultNTxEngine;
import net.thevpc.ntexup.engine.impl.NTxCompiledDocumentImpl;
import net.thevpc.ntexup.engine.renderer.dump.DumpDocumentRenderer;
import net.thevpc.nuts.Nuts;
import net.thevpc.nuts.io.NPath;
import org.junit.Test;

import javax.imageio.ImageIO;
import java.io.File;
import java.io.FileWriter;

import static org.junit.Assert.assertTrue;

public class CircuitRenderTest {

    @Test
    public void circuitsRenderAndDump() throws Exception {
        Nuts.openWorkspace().share();
        NTxEngine engine = new DefaultNTxEngine();
        String deck = "page { grid((2,2)) {\n"
                + "  smith-circuit(kind:\"single-stub\", d:0.152, l:0.152, stub:\"short\", stub-position:\"shunt\")\n"
                + "  smith-circuit(kind:\"double-stub\", d:0.10, s:0.125, l1:0.12, l2:0.18)\n"
                + "  smith-circuit(kind:\"quarter-wave\", zt:70.71)\n"
                + "  smith-circuit(kind:\"l-network\", topology:\"series-L+shunt-C\", freq:1e9)\n"
                + "} }\n";
        File f = File.createTempFile("rf-circuit-", ".ntx");
        f.deleteOnExit();
        try (FileWriter w = new FileWriter(f)) {
            w.write(deck);
        }
        NTxCompiledDocument doc = engine.loadDocument(NPath.of(f.toPath()));
        assertTrue(((NTxCompiledDocumentImpl) doc).isSuccessfullyLoaded());
        NTxDocumentStreamRendererConfig cfg = new NTxDocumentStreamRendererConfig()
                .setPageWidth(640).setPageHeight(640).setDpi(72);
        String text = new DumpDocumentRenderer(engine, cfg).renderDump(doc).toString();
        assertTrue(text.contains("smith-circuit"));
        assertTrue(text.contains("single-stub"));
        assertTrue(text.contains("double-stub"));
        assertTrue(text.contains("quarter-wave"));
        assertTrue(text.contains("l-network"));
        java.awt.image.BufferedImage img = engine.renderImage(doc.page(0).get(),
                new NTxNodeRendererConfig(640, 640).withAnimate(false).withPrint(true));
        ImageIO.write(img, "png", new File("target/circuits.png"));
    }
}
