package xyz.wagyourtail.jvmdg.j9.stub.java_base;

import xyz.wagyourtail.jvmdg.version.Stub;

import java.nio.CharBuffer;

/**
 * Java 9 {@code CharBuffer} members: the covariant family
 * ({@code flip/clear/position/limit/mark/reset/rewind} return
 * {@code CharBuffer} on 9+ but {@code Buffer} on 8) plus the new
 * {@code slice(int,int)}.
 */
public class J_N_CharBuffer {

    @Stub
    public static CharBuffer slice(CharBuffer self, int index, int length) {
        if (index < 0 || length < 0 || length > self.limit() - index) {
            throw new IndexOutOfBoundsException("index: " + index + ", length: " + length + ", limit: " + self.limit());
        }
        CharBuffer dup = self.duplicate();
        dup.limit(index + length);
        dup.position(index);
        return dup.slice();
    }

    @Stub
    public static CharBuffer flip(CharBuffer self) {
        self.flip();
        return self;
    }

    @Stub
    public static CharBuffer clear(CharBuffer self) {
        self.clear();
        return self;
    }

    @Stub
    public static CharBuffer position(CharBuffer self, int newPosition) {
        self.position(newPosition);
        return self;
    }

    @Stub
    public static CharBuffer limit(CharBuffer self, int newLimit) {
        self.limit(newLimit);
        return self;
    }

    @Stub
    public static CharBuffer mark(CharBuffer self) {
        self.mark();
        return self;
    }

    @Stub
    public static CharBuffer reset(CharBuffer self) {
        self.reset();
        return self;
    }

    @Stub
    public static CharBuffer rewind(CharBuffer self) {
        self.rewind();
        return self;
    }

}
