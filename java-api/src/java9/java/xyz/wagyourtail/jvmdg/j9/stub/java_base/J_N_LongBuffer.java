package xyz.wagyourtail.jvmdg.j9.stub.java_base;

import xyz.wagyourtail.jvmdg.version.Stub;

import java.nio.LongBuffer;

/**
 * Java 9 {@code LongBuffer} members: the covariant family
 * ({@code flip/clear/position/limit/mark/reset/rewind} return
 * {@code LongBuffer} on 9+ but {@code Buffer} on 8). {@code slice(int,int)}
 * sits on the j13 stub instead — package-private on 9–12, public since 13.
 */
public class J_N_LongBuffer {

    @Stub
    public static LongBuffer flip(LongBuffer self) {
        self.flip();
        return self;
    }

    @Stub
    public static LongBuffer clear(LongBuffer self) {
        self.clear();
        return self;
    }

    @Stub
    public static LongBuffer position(LongBuffer self, int newPosition) {
        self.position(newPosition);
        return self;
    }

    @Stub
    public static LongBuffer limit(LongBuffer self, int newLimit) {
        self.limit(newLimit);
        return self;
    }

    @Stub
    public static LongBuffer mark(LongBuffer self) {
        self.mark();
        return self;
    }

    @Stub
    public static LongBuffer reset(LongBuffer self) {
        self.reset();
        return self;
    }

    @Stub
    public static LongBuffer rewind(LongBuffer self) {
        self.rewind();
        return self;
    }

}
