package xyz.wagyourtail.jvmdg.j9.stub.java_base;

import xyz.wagyourtail.jvmdg.version.Stub;

import java.nio.DoubleBuffer;

/**
 * Java 9 {@code DoubleBuffer} members: the covariant family
 * ({@code flip/clear/position/limit/mark/reset/rewind} return
 * {@code DoubleBuffer} on 9+ but {@code Buffer} on 8) plus the new
 * {@code slice(int,int)}.
 */
public class J_N_DoubleBuffer {

    @Stub
    public static DoubleBuffer slice(DoubleBuffer self, int index, int length) {
        if (index < 0 || length < 0 || length > self.limit() - index) {
            throw new IndexOutOfBoundsException("index: " + index + ", length: " + length + ", limit: " + self.limit());
        }
        DoubleBuffer dup = self.duplicate();
        dup.limit(index + length);
        dup.position(index);
        return dup.slice();
    }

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
