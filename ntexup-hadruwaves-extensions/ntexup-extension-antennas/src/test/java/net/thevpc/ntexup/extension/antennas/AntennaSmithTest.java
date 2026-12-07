package net.thevpc.ntexup.extension.antennas;

import net.thevpc.ntexup.api.engine.NTxCompiledDocument;
import net.thevpc.ntexup.api.engine.NTxEngine;
import net.thevpc.ntexup.api.renderer.NTxDocumentStreamRendererConfig;
import net.thevpc.ntexup.api.renderer.NTxNodeRendererConfig;
import net.thevpc.ntexup.engine.impl.DefaultNTxEngine;
import net.thevpc.ntexup.engine.impl.NTxCompiledDocumentImpl;
import net.thevpc.ntexup.engine.renderer.dump.DumpDocumentRenderer;
import net.thevpc.ntexup.extension.antennas.phys.Complex2;
import net.thevpc.ntexup.extension.antennas.phys.DipoleImpedance;
import net.thevpc.nuts.Nuts;
import net.thevpc.nuts.elem.NElement;
import net.thevpc.nuts.io.NPath;
import org.junit.Test;

import javax.imageio.ImageIO;
import java.io.File;
import java.io.FileWriter;

import static org.junit.Assert.assertTrue;

public class AntennaSmithTest {

    @Test
    public void dipoleImpedanceIsPhysical() {
        Complex2 half = DipoleImpedance.inputImpedance(0.5);
        assertTrue("half-wave resistance should be around 73 Ω", Math.abs(half.re() - 73.1) < 2.0);
        assertTrue("half-wave reactance should be near resonance", Math.abs(half.im()) < 5.0);
        Complex2 full = DipoleImpedance.inputImpedance(1.0);
        assertTrue("full-wave resistance should be positive", full.re() > 100);
        Complex2 shortD = DipoleImpedance.inputImpedance(0.1);
        assertTrue("short dipole resistance should be small and positive", shortD.re() > 0 && shortD.re() < 10);
    }

    @Test
    public void antennaSmithAndTableRender() throws Exception {
        Nuts.openWorkspace().share();
        NTxEngine engine = new DefaultNTxEngine();
        String deck = "page {\n"
                + "  antenna-smith(size:(60,60), length:0.5, freq:1e9, show-match:true,\n"
                + "      title:\"Dipole on Smith chart\", z0:50)\n"
                + "}\n"
                + "page {\n"
                + "  antenna-smith(size:(60,60), length-start:0.35, length-stop:1.2, length-count:31,\n"
                + "      design-length:0.5, show-match:false, title:\"Dipole length sweep\")\n"
                + "}\n"
                + "page {\n"
                + "  antenna-input-impedance(size:(60,40), length:0.5, design-freq:1e9,\n"
                + "      freq-start:0.8e9, freq-stop:1.2e9, freq-count:9)\n"
                + "}\n";
        File f = File.createTempFile("rf-antenna-", ".ntx");
        f.deleteOnExit();
        try (FileWriter w = new FileWriter(f)) {
            w.write(deck);
        }
        NTxCompiledDocument doc = engine.loadDocument(NPath.of(f.toPath()));
        assertTrue(((NTxCompiledDocumentImpl) doc).isSuccessfullyLoaded());
        assertTrue(doc.pages().size() == 3);
        NTxDocumentStreamRendererConfig cfg = new NTxDocumentStreamRendererConfig()
                .setPageWidth(768).setPageHeight(768).setDpi(72);
        NElement dump = new DumpDocumentRenderer(engine, cfg).renderDump(doc);
        String text = dump.toString();
        try (FileWriter w = new FileWriter("target/antenna-smith.tson")) {
            w.write(text);
        }
        assertTrue("antenna-smith payload", text.contains("antenna-smith"));
        assertTrue("antenna table payload", text.contains("antenna-input-impedance"));
        assertTrue("single stub match should be present", text.contains("stub"));
        for (int i = 0; i < doc.pages().size(); i++) {
            java.awt.image.BufferedImage img = engine.renderImage(doc.page(i).get(),
                    new NTxNodeRendererConfig(768, 768).withAnimate(false).withPrint(true));
            ImageIO.write(img, "png", new File("target/antenna-" + (i + 1) + ".png"));
        }
    }
}
