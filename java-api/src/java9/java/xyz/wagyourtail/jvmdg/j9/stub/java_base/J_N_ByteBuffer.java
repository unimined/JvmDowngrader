package xyz.wagyourtail.jvmdg.j9.stub.java_base;

import xyz.wagyourtail.jvmdg.version.Stub;

import java.nio.ByteBuffer;

/**
 * Java 9 {@code ByteBuffer} members: the covariant family
 * ({@code flip/clear/position/limit/mark/reset/rewind} return
 * {@code ByteBuffer} on 9+ but {@code Buffer} on 8) plus the new
 * {@code slice(int,int)}.
 */
public class J_N_ByteBuffer {

    @Stub
    public static ByteBuffer slice(ByteBuffer self, int index, int length) {
        if (index < 0 || length < 0 || length > self.limit() - index) {
            throw new IndexOutOfBoundsException("index: " + index + ", length: " + length + ", limit: " + self.limit());
        }
        ByteBuffer dup = self.duplicate();
        dup.limit(index + length);
        dup.position(index);
        return dup.slice();
    }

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
