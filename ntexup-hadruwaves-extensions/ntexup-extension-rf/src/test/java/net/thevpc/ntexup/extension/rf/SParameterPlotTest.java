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

public class SParameterPlotTest {

    @Test
    public void inlineSweepDump() throws Exception {
        Nuts.openWorkspace().share();
        NTxEngine engine = new DefaultNTxEngine();
        File f = File.createTempFile("rf-sp-", ".ntx");
        f.deleteOnExit();
        try (FileWriter w = new FileWriter(f)) {
            w.write("page { s-parameter-plot(parameter:\"S11\", mode:\"db\", "
                    + "data:\"1e9,0.4,0.2;2e9,0.2,-0.3;3e9,0.5,0.1\") }\n");
        }
        NTxCompiledDocument doc = engine.loadDocument(NPath.of(f.toPath()));
        assertTrue(((NTxCompiledDocumentImpl) doc).isSuccessfullyLoaded());
        NTxDocumentStreamRendererConfig cfg = new NTxDocumentStreamRendererConfig()
                .setPageWidth(640).setPageHeight(480).setDpi(72);
        String text = new DumpDocumentRenderer(engine, cfg).renderDump(doc).toString();
        assertTrue(text.contains("s-parameter-plot"));
        assertTrue(text.contains("count:3"));
    }
}
