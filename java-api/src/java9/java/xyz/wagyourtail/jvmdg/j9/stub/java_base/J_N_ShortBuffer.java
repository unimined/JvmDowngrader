package xyz.wagyourtail.jvmdg.j9.stub.java_base;

import xyz.wagyourtail.jvmdg.version.Stub;

import java.nio.ShortBuffer;

/**
 * Java 9 {@code ShortBuffer} members: the covariant family
 * ({@code flip/clear/position/limit/mark/reset/rewind} return
 * {@code ShortBuffer} on 9+ but {@code Buffer} on 8). {@code slice(int,int)}
 * sits on the j13 stub instead — package-private on 9–12, public since 13.
 */
public class J_N_ShortBuffer {

    @Stub
    public static ShortBuffer flip(ShortBuffer self) {
        self.flip();
        return self;
    }

    @Stub
    public static ShortBuffer clear(ShortBuffer self) {
        self.clear();
        return self;
    }

    @Stub
    public static ShortBuffer position(ShortBuffer self, int newPosition) {
        self.position(newPosition);
        return self;
    }

    @Stub
    public static ShortBuffer limit(ShortBuffer self, int newLimit) {
        self.limit(newLimit);
        return self;
    }

    @Stub
    public static ShortBuffer mark(ShortBuffer self) {
        self.mark();
        return self;
    }

    @Stub
    public static ShortBuffer reset(ShortBuffer self) {
        self.reset();
        return self;
    }

    @Stub
    public static ShortBuffer rewind(ShortBuffer self) {
        self.rewind();
        return self;
    }

}
