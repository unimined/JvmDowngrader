package xyz.wagyourtail.jvmdg.j9.stub.java_base;

import xyz.wagyourtail.jvmdg.version.Stub;

import java.nio.DoubleBuffer;

/**
 * Java 9 {@code DoubleBuffer} members: the covariant family
 * ({@code flip/clear/position/limit/mark/reset/rewind} return
 * {@code DoubleBuffer} on 9+ but {@code Buffer} on 8). {@code slice(int,int)}
 * sits on the j13 stub instead — package-private on 9–12, public since 13.
 */
public class J_N_DoubleBuffer {

    @Stub
    public static DoubleBuffer flip(DoubleBuffer self) {
        self.flip();
        return self;
    }

    @Stub
    public static DoubleBuffer clear(DoubleBuffer self) {
        self.clear();
        return self;
    }

    @Stub
    public static DoubleBuffer position(DoubleBuffer self, int newPosition) {
        self.position(newPosition);
        return self;
    }

    @Stub
    public static DoubleBuffer limit(DoubleBuffer self, int newLimit) {
        self.limit(newLimit);
        return self;
    }

    @Stub
    public static DoubleBuffer mark(DoubleBuffer self) {
        self.mark();
        return self;
    }

    @Stub
    public static DoubleBuffer reset(DoubleBuffer self) {
        self.reset();
        return self;
    }

    @Stub
    public static DoubleBuffer rewind(DoubleBuffer self) {
        self.rewind();
        return self;
    }

}
