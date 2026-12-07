package net.thevpc.ntexup.extension.rf.scenario;

import net.thevpc.ntexup.api.engine.NTxCompiledDocument;
import net.thevpc.ntexup.api.engine.NTxEngine;
import net.thevpc.ntexup.api.renderer.NTxDocumentStreamRendererConfig;
import net.thevpc.ntexup.api.renderer.NTxNodeRendererConfig;
import net.thevpc.ntexup.engine.impl.DefaultNTxEngine;
import net.thevpc.ntexup.engine.impl.NTxCompiledDocumentImpl;
import net.thevpc.ntexup.engine.renderer.dump.DumpDocumentRenderer;
import net.thevpc.nuts.Nuts;
import net.thevpc.nuts.elem.NElement;
import net.thevpc.nuts.io.NPath;
import org.junit.Test;

import javax.imageio.ImageIO;
import java.io.File;
import java.io.FileWriter;

import static org.junit.Assert.assertTrue;

public class ScenarioRenderTest {

    private static final String DECK = "page {\n"
            + "  smith-single-stub(znL:\"2\", size:(100,100), title:\"Single stub\")\n"
            + "}\n"
            + "page {\n"
            + "  smith-single-stub(znL:\"2\", solution:2, stub:\"open\", size:(100,100))\n"
            + "}\n"
            + "page {\n"
            + "  smith-double-stub(ynL:\"2+j1\", d1:0.1, spacing:0.125, size:(100,100))\n"
            + "}\n"
            + "page {\n"
            + "  smith-double-stub(ynL:\"3+j0.5\", d1:0, spacing:0.125, fix:true, size:(100,100))\n"
            + "}\n"
            + "page {\n"
            + "  smith-quarter-wave(zL:\"100\", size:(100,100))\n"
            + "}\n"
            + "page {\n"
            + "  smith-l-match(zL:\"100+j30\", freq:2.4e9, size:(100,100))\n"
            + "}\n"
            + "page {\n"
            + "  smith-vswr-demo(znL:\"2+j1\", size:(100,100))\n"
            + "}\n";

    @Test
    public void allScenariosLoadAndDump() throws Exception {
        Nuts.openWorkspace().share();
        NTxEngine engine = new DefaultNTxEngine();
        File f = File.createTempFile("rf-scenarios-", ".ntx");
        f.deleteOnExit();
        try (FileWriter w = new FileWriter(f)) {
            w.write(DECK);
        }
        NTxCompiledDocument doc = engine.loadDocument(NPath.of(f.toPath()));
        assertTrue(((NTxCompiledDocumentImpl) doc).isSuccessfullyLoaded());
        assertTrue("expected 7 pages", doc.pages().size() == 7);

        NTxDocumentStreamRendererConfig cfg = new NTxDocumentStreamRendererConfig()
                .setPageWidth(640).setPageHeight(640).setDpi(72);
        NElement dump = new DumpDocumentRenderer(engine, cfg).renderDump(doc);
        String text = dump.toString();
        try (FileWriter w = new FileWriter("target/scenarios.tson")) {
            w.write(text);
        }
        assertTrue("dump should contain single-stub scenario", text.contains("\"single-stub\""));
        assertTrue("dump should contain double-stub scenario", text.contains("\"double-stub\""));
        assertTrue("dump should contain quarter-wave scenario", text.contains("\"quarter-wave\""));
        assertTrue("dump should contain l-match scenario", text.contains("\"l-match\""));
        assertTrue("dump should contain vswr scenario", text.contains("\"vswr-demo\""));
        assertTrue("matched scenarios should report final=0", text.contains("final=0"));

        for (int i = 0; i < doc.pages().size(); i++) {
            java.awt.image.BufferedImage img = engine.renderImage(doc.page(i).get(),
                    new NTxNodeRendererConfig(640, 640).withAnimate(false).withPrint(true));
            ImageIO.write(img, "png", new File("target/scenario-" + (i + 1) + ".png"));
        }
    }

    @Test
    public void staticStepIsDeterministic() throws Exception {
        String deck = "page {\n"
                + "  smith-single-stub(znL:\"2\", size:(100,100), step:3, progress:0.5, panel:false)\n"
                + "}\n";
        Nuts.openWorkspace().share();
        NTxEngine engine = new DefaultNTxEngine();
        File f = File.createTempFile("rf-step-", ".ntx");
        f.deleteOnExit();
        try (FileWriter w = new FileWriter(f)) {
            w.write(deck);
        }
        NTxCompiledDocument doc = engine.loadDocument(NPath.of(f.toPath()));
        NTxDocumentStreamRendererConfig cfg = new NTxDocumentStreamRendererConfig()
                .setPageWidth(640).setPageHeight(640).setDpi(72);
        NElement dump = new DumpDocumentRenderer(engine, cfg).renderDump(doc);
        String text = dump.toString();
        assertTrue(text.contains("currentStep:3"));
        assertTrue(text.contains("progress:0.5"));
    }
}
