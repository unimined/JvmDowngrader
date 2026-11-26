package xyz.wagyourtail.jvmdg.j9.stub.java_base;

import xyz.wagyourtail.jvmdg.version.Stub;

import java.nio.FloatBuffer;

/**
 * Java 9 {@code FloatBuffer} members: the covariant family
 * ({@code flip/clear/position/limit/mark/reset/rewind} return
 * {@code FloatBuffer} on 9+ but {@code Buffer} on 8) plus the new
 * {@code slice(int,int)}.
 */
public class J_N_FloatBuffer {

    @Stub
    public static FloatBuffer slice(FloatBuffer self, int index, int length) {
        if (index < 0 || length < 0 || length > self.limit() - index) {
            throw new IndexOutOfBoundsException("index: " + index + ", length: " + length + ", limit: " + self.limit());
        }
        FloatBuffer dup = self.duplicate();
        dup.limit(index + length);
        dup.position(index);
        return dup.slice();
    }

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
