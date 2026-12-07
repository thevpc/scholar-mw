package net.thevpc.ntexup.extension.rf;

import net.thevpc.ntexup.api.engine.NTxCompiledDocument;
import net.thevpc.ntexup.api.engine.NTxEngine;
import net.thevpc.ntexup.api.renderer.NTxDocumentStreamRendererConfig;
import net.thevpc.ntexup.engine.impl.DefaultNTxEngine;
import net.thevpc.ntexup.engine.impl.NTxCompiledDocumentImpl;
import net.thevpc.ntexup.engine.renderer.dump.DumpDocumentRenderer;
import net.thevpc.nuts.Nuts;
import net.thevpc.nuts.io.NPath;
import org.junit.Test;

import java.io.File;
import java.io.FileWriter;

import static org.junit.Assert.assertTrue;

public class StandingWaveTest {

    @Test
    public void standingWaveDump() throws Exception {
        Nuts.openWorkspace().share();
        NTxEngine engine = new DefaultNTxEngine();
        File f = File.createTempFile("rf-sw-", ".ntx");
        f.deleteOnExit();
        try (FileWriter w = new FileWriter(f)) {
            w.write("page { standing-wave(zn-l:\"2\", d:0.5) }\n");
        }
        NTxCompiledDocument doc = engine.loadDocument(NPath.of(f.toPath()));
        assertTrue(((NTxCompiledDocumentImpl) doc).isSuccessfullyLoaded());
        NTxDocumentStreamRendererConfig cfg = new NTxDocumentStreamRendererConfig()
                .setPageWidth(640).setPageHeight(480).setDpi(72);
        String text = new DumpDocumentRenderer(engine, cfg).renderDump(doc).toString();
        try (FileWriter w = new FileWriter("target/standing.tson")) { w.write(text); }
        assertTrue(text.contains("standing-wave"));
        assertTrue("zL should be parsed", text.contains("zL:[2.0,0.0]"));
        assertTrue("zL=2 gives VSWR=2", text.contains("vswr:1.999"));
    }
}
