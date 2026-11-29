package com.chi__you.cuisinejournal;

import java.nio.file.Path;

/** ModDev's runtime working directory is separate from source-contract fixtures. */
public final class PortTestPaths {
    private PortTestPaths() {}
    public static Path of(String first, String... more) {
        Path relative = Path.of(first, more);
        return Path.of(System.getProperty("cuisinejournal.projectRoot", ".")).resolve(relative);
    }
}
