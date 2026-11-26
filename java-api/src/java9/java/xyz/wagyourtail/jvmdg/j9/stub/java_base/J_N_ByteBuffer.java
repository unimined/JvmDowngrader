package xyz.wagyourtail.jvmdg.j9.stub.java_base;

import xyz.wagyourtail.jvmdg.version.Stub;

import java.nio.ByteBuffer;

/**
 * Java 9 {@code ByteBuffer} members: the covariant family
 * ({@code flip/clear/position/limit/mark/reset/rewind} return
 * {@code ByteBuffer} on 9+ but {@code Buffer} on 8). {@code slice(int,int)}
 * sits on the j13 stub instead — package-private on 9–12, public since 13.
 */
public class J_N_ByteBuffer {

    @Stub
    public static ByteBuffer flip(ByteBuffer self) {
        self.flip();
        return self;
    }

    @Stub
    public static ByteBuffer clear(ByteBuffer self) {
        self.clear();
        return self;
    }

    @Stub
    public static ByteBuffer position(ByteBuffer self, int newPosition) {
        self.position(newPosition);
        return self;
    }

    @Stub
    public static ByteBuffer limit(ByteBuffer self, int newLimit) {
        self.limit(newLimit);
        return self;
    }

    @Stub
    public static ByteBuffer mark(ByteBuffer self) {
        self.mark();
        return self;
    }

    @Stub
    public static ByteBuffer reset(ByteBuffer self) {
        self.reset();
        return self;
    }

    @Stub
    public static ByteBuffer rewind(ByteBuffer self) {
        self.rewind();
        return self;
    }

}
