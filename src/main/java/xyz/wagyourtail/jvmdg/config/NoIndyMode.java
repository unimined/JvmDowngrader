package xyz.wagyourtail.jvmdg.config;

/**
 * Indy/condy policy ({@code --noIndy} / {@code No-Indy}) — which
 * {@code invokedynamic}/{@code ConstantDynamic} sites survive the
 * post-chain sweep.
 */
public enum NoIndyMode {
    /** keep every site — no sweep (default) */
    NONE,
    /**
     * keep only sites whose bootstrap is a JDK API native at the output
     * target — lambda metafactory (&#8805;8), string concat (&#8805;9),
     * records (&#8805;16), pattern-switch (&#8805;21) and ldc'd
     * {@code ConstantDynamic} (&#8805;11). Everything else — jvmdg's own
     * dispatch/gained/polymorphic sites and third-party bootstraps —
     * desugars. For consumers that understand standard javac indys but
     * reject custom bootstrap shapes.
     */
    NEWER,
    /** desugar every site — output contains zero indy/condy */
    ALL
}
