package net.thevpc.ntexup.extension.rf;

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

public class DataSourceTest {

    @Test
    public void csvTouchstoneAndAnalyticSources() throws Exception {
        File csv = File.createTempFile("rf-curve-", ".csv");
        csv.deleteOnExit();
        try (FileWriter w = new FileWriter(csv)) {
            w.write("# re,im,freq\n50,0,1e9\n60,20,2e9\n");
        }
        File s1p = File.createTempFile("rf-curve-", ".s1p");
        s1p.deleteOnExit();
        try (FileWriter w = new FileWriter(s1p)) {
            w.write("! test\n# HZ S RI R 50\n1e9 0.4 0.2\n2e9 0.5 -0.1\n");
        }
        Nuts.openWorkspace().share();
        NTxEngine engine = new DefaultNTxEngine();
        String deck = "page {\n"
                + "  smith-chart(size:(100,100), mode:\"z\") {\n"
                + "    smith-curve(csv:\"" + csv.getAbsolutePath() + "\", kind:\"z\")\n"
                + "  }\n"
                + "}\n"
                + "page {\n"
                + "  smith-chart(size:(100,100), mode:\"z\") {\n"
                + "    smith-curve(touchstone:\"" + s1p.getAbsolutePath() + "\", parameter:\"S11\")\n"
                + "  }\n"
                + "}\n"
                + "page {\n"
                + "  smith-chart(size:(100,100), mode:\"z\") {\n"
                + "    smith-curve(source:\"rlc-series\", r:10, l:5e-9, c:2e-12,\n"
                + "        freq-start:1e9, freq-stop:3e9, freq-count:11)\n"
                + "  }\n"
                + "}\n";
        File f = File.createTempFile("rf-sources-", ".ntx");
        f.deleteOnExit();
        try (FileWriter w = new FileWriter(f)) {
            w.write(deck);
        }
        NTxCompiledDocument doc = engine.loadDocument(NPath.of(f.toPath()));
        assertTrue(((NTxCompiledDocumentImpl) doc).isSuccessfullyLoaded());
        assertTrue(doc.pages().size() == 3);
        NTxDocumentStreamRendererConfig cfg = new NTxDocumentStreamRendererConfig()
                .setPageWidth(640).setPageHeight(640).setDpi(72);
        NElement dump = new DumpDocumentRenderer(engine, cfg).renderDump(doc);
        String text = dump.toString();
        try (FileWriter w = new FileWriter("target/sources.tson")) {
            w.write(text);
        }
        assertTrue("csv curve should have 2 points", text.contains("count:2"));
        assertTrue("analytic curve should have 11 points", text.contains("count:11"));
        assertTrue("three curves expected", count(text, "kind:\"curve\"") >= 3);
    }

    private static int count(String s, String sub) {
        int n = 0;
        int i = 0;
        while ((i = s.indexOf(sub, i)) >= 0) {
            n++;
            i += sub.length();
        }
        return n;
    }
}
