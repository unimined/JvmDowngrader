package xyz.wagyourtail.jvmdg.j9.stub.java_base;

import xyz.wagyourtail.jvmdg.version.Stub;

import java.nio.ShortBuffer;

/**
 * Java 9 {@code ShortBuffer} members: the covariant family
 * ({@code flip/clear/position/limit/mark/reset/rewind} return
 * {@code ShortBuffer} on 9+ but {@code Buffer} on 8) plus the new
 * {@code slice(int,int)}.
 */
public class J_N_ShortBuffer {

    @Stub
    public static ShortBuffer slice(ShortBuffer self, int index, int length) {
        if (index < 0 || length < 0 || length > self.limit() - index) {
            throw new IndexOutOfBoundsException("index: " + index + ", length: " + length + ", limit: " + self.limit());
        }
        ShortBuffer dup = self.duplicate();
        dup.limit(index + length);
        dup.position(index);
        return dup.slice();
    }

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
