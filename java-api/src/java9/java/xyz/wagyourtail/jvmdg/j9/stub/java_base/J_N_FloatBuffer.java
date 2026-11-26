package xyz.wagyourtail.jvmdg.j9.stub.java_base;

import xyz.wagyourtail.jvmdg.version.Stub;

import java.nio.FloatBuffer;

/**
 * Java 9 {@code FloatBuffer} members: the covariant family
 * ({@code flip/clear/position/limit/mark/reset/rewind} return
 * {@code FloatBuffer} on 9+ but {@code Buffer} on 8). {@code slice(int,int)}
 * sits on the j13 stub instead — package-private on 9–12, public since 13.
 */
public class J_N_FloatBuffer {

    @Stub
    public static FloatBuffer flip(FloatBuffer self) {
        self.flip();
        return self;
    }

    @Stub
    public static FloatBuffer clear(FloatBuffer self) {
        self.clear();
        return self;
    }

    @Stub
    public static FloatBuffer position(FloatBuffer self, int newPosition) {
        self.position(newPosition);
        return self;
    }

    @Stub
    public static FloatBuffer limit(FloatBuffer self, int newLimit) {
        self.limit(newLimit);
        return self;
    }

    @Stub
    public static FloatBuffer mark(FloatBuffer self) {
        self.mark();
        return self;
    }

    @Stub
    public static FloatBuffer reset(FloatBuffer self) {
        self.reset();
        return self;
    }

    @Stub
    public static FloatBuffer rewind(FloatBuffer self) {
        self.rewind();
        return self;
    }

}
