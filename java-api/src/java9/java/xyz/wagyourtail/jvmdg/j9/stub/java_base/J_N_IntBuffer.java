package xyz.wagyourtail.jvmdg.j9.stub.java_base;

import xyz.wagyourtail.jvmdg.version.Stub;

import java.nio.IntBuffer;

/**
 * Java 9 {@code IntBuffer} members: the covariant family
 * ({@code flip/clear/position/limit/mark/reset/rewind} return
 * {@code IntBuffer} on 9+ but {@code Buffer} on 8). {@code slice(int,int)}
 * sits on the j13 stub instead — package-private on 9–12, public since 13.
 */
public class J_N_IntBuffer {

    @Stub
    public static IntBuffer flip(IntBuffer self) {
        self.flip();
        return self;
    }

    @Stub
    public static IntBuffer clear(IntBuffer self) {
        self.clear();
        return self;
    }

    @Stub
    public static IntBuffer position(IntBuffer self, int newPosition) {
        self.position(newPosition);
        return self;
    }

    @Stub
    public static IntBuffer limit(IntBuffer self, int newLimit) {
        self.limit(newLimit);
        return self;
    }

    @Stub
    public static IntBuffer mark(IntBuffer self) {
        self.mark();
        return self;
    }

    @Stub
    public static IntBuffer reset(IntBuffer self) {
        self.reset();
        return self;
    }

    @Stub
    public static IntBuffer rewind(IntBuffer self) {
        self.rewind();
        return self;
    }

}
