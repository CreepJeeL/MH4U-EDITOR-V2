package com.example.mh4ueditor.core;

import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

import java.io.File;
import java.nio.file.Files;
import java.util.List;
import org.junit.Test;

/** Pembungkus JUnit untuk {@link CoreSelfTest}; ini yang dijalankan oleh `gradle testDebugUnitTest` (dan CI). */
public class CoreSelfTestJUnit {
    @Test
    public void syntheticSaveSuite() throws Exception {
        List<String> failures = CoreSelfTest.runSynthetic();
        assertTrue("Tes gagal:\n" + String.join("\n", failures), failures.isEmpty());
    }

    /** Hanya berjalan bila MH4U_USER1 menunjuk ke file user1 terenkripsi milik Anda (tidak disertakan di repo). */
    @Test
    public void realSaveSuiteIfProvided() throws Exception {
        String path = System.getenv("MH4U_USER1");
        assumeTrue("MH4U_USER1 tidak diset", path != null && new File(path).isFile());
        List<String> failures = CoreSelfTest.runRealSave(Files.readAllBytes(new File(path).toPath()));
        assertTrue("Tes save asli gagal:\n" + String.join("\n", failures), failures.isEmpty());
    }
}
