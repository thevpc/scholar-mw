package net.thevpc.ntexup.extension.rf;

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

public class LayerRenderTest {

    @Test
    public void allLayersRenderAndDump() throws Exception {
        Nuts.openWorkspace().share();
        NTxEngine engine = new DefaultNTxEngine();
        String deck = "page {\n"
                + "  smith-chart(name:\"chart\", size:(100,100), z0:50, mode:\"zy\", grid:\"standard\",\n"
                + "      labels:true, outer-scales:\"wtg\", show-vswr-scale:true, title:\"Layers\") {\n"
                + "    smith-point(zn:\"2+j1\", label:\"Z_L\", name:\"L1\", marker:\"square\")\n"
                + "    smith-series(from:\"L1\", x:1.0, name:\"S1\", color:\"#f57c00\")\n"
                + "    smith-shunt(from:\"S1\", b:-0.5, name:\"S2\", color:\"#8e24aa\")\n"
                + "    smith-line-move(from:\"L1\", d:0.152, toward:\"generator\", name:\"M1\")\n"
                + "    smith-circle(kind:\"r\", value:1, highlight:true)\n"
                + "    smith-arc(from:\"L1\", to:(0,0), on:\"gamma\", direction:\"cw\", arrow:true)\n"
                + "    smith-curve(kind:\"z\", data:\"50+j0;50+j50;100+j50\", marker-every:1,\n"
                + "        marker-labels:true, frequencies:[1e9,2e9,3e9], color:\"#1565c0\")\n"
                + "  }\n"
                + "}\n";
        File f = File.createTempFile("rf-layers-", ".ntx");
        f.deleteOnExit();
        try (FileWriter w = new FileWriter(f)) {
            w.write(deck);
        }
        NTxCompiledDocument doc = engine.loadDocument(NPath.of(f.toPath()));
        assertTrue(((NTxCompiledDocumentImpl) doc).isSuccessfullyLoaded());
        NTxDocumentStreamRendererConfig cfg = new NTxDocumentStreamRendererConfig()
                .setPageWidth(640).setPageHeight(640).setDpi(72);
        NElement dump = new DumpDocumentRenderer(engine, cfg).renderDump(doc);
        String text = dump.toString();
        try (FileWriter w = new FileWriter("target/layers.tson")) {
            w.write(text);
        }
        assertTrue("point layer", text.contains("kind:\"point\""));
        assertTrue("series layer", text.contains("kind:\"series\""));
        assertTrue("shunt layer", text.contains("kind:\"shunt\""));
        assertTrue("line move layer", text.contains("kind:\"line-move\""));
        assertTrue("circle layer", text.contains("kind:\"circle\""));
        assertTrue("arc layer", text.contains("kind:\"arc\""));
        assertTrue("curve layer", text.contains("kind:\"curve\""));
        assertTrue("chart registers named points", text.contains("L1") && text.contains("S1"));

        java.awt.image.BufferedImage img = engine.renderImage(doc.page(0).get(),
                new NTxNodeRendererConfig(640, 640).withAnimate(false).withPrint(true));
        ImageIO.write(img, "png", new File("target/layers.png"));
    }
}
