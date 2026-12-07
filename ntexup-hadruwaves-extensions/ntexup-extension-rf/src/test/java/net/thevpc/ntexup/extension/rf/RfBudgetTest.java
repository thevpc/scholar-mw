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

public class RfBudgetTest {

    @Test
    public void cascadeDump() throws Exception {
        Nuts.openWorkspace().share();
        NTxEngine engine = new DefaultNTxEngine();
        File f = File.createTempFile("rf-budget-", ".ntx");
        f.deleteOnExit();
        try (FileWriter w = new FileWriter(f)) {
            w.write("page { rf-budget(stages:\"LNA,20,1.5;Filter,-3,3;Mixer,-8,9\") }\n");
        }
        NTxCompiledDocument doc = engine.loadDocument(NPath.of(f.toPath()));
        assertTrue(((NTxCompiledDocumentImpl) doc).isSuccessfullyLoaded());
        NTxDocumentStreamRendererConfig cfg = new NTxDocumentStreamRendererConfig()
                .setPageWidth(640).setPageHeight(480).setDpi(72);
        String text = new DumpDocumentRenderer(engine, cfg).renderDump(doc).toString();
        assertTrue(text.contains("rf-budget"));
        assertTrue(text.contains("stages:3"));
    }
}
