package xyz.wagyourtail.jvmdg.j9.stub.java_base;

import xyz.wagyourtail.jvmdg.version.Stub;

import java.nio.CharBuffer;

/**
 * Java 9 {@code CharBuffer} members: the covariant family
 * ({@code flip/clear/position/limit/mark/reset/rewind} return
 * {@code CharBuffer} on 9+ but {@code Buffer} on 8). {@code slice(int,int)}
 * sits on the j13 stub instead — package-private on 9–12, public since 13.
 */
public class J_N_CharBuffer {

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
