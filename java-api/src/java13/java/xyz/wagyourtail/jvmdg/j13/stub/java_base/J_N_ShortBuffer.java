package xyz.wagyourtail.jvmdg.j13.stub.java_base;

import xyz.wagyourtail.jvmdg.version.Stub;

import java.nio.ReadOnlyBufferException;
import java.nio.ShortBuffer;
import java.util.Objects;

public class J_N_ShortBuffer {

    @Stub
    public static ShortBuffer get(ShortBuffer self, int index, short[] dst) {
        return get(self, index, dst, 0, dst.length);
    }

    @Stub
    public static ShortBuffer get(ShortBuffer self, int index, short[] dst, int offset, int length) {
        Objects.checkFromIndexSize(index, length, self.limit());
        Objects.checkFromIndexSize(offset, length, dst.length);
        int end = offset + length;
        for (int i = offset, j = index; i < end; i++, j++)
            dst[i] = self.get(j);
        return self;
    }

    @Stub
    public static ShortBuffer put(ShortBuffer self, int index, short[] src) {
        return put(self, index, src, 0, src.length);
    }

    @Stub
    public static ShortBuffer put(ShortBuffer self, int index, short[] src, int offset, int length) {
        if (self.isReadOnly())
            throw new ReadOnlyBufferException();
        Objects.checkFromIndexSize(index, length, self.limit());
        Objects.checkFromIndexSize(offset, length, src.length);
        int end = offset + length;
        for (int i = offset, j = index; i < end; i++, j++)
            self.put(j, src[i]);
        return self;
    }

    /**
     * {@code slice(int,int)} is public only since 13 — the member exists
     * package-private on 9–12, so pre-13 callsites still need the stub.
     */
    @Stub
    public static ShortBuffer slice(ShortBuffer self, int index, int length) {
        Objects.checkFromIndexSize(index, length, self.limit());
        ShortBuffer dup = self.duplicate();
        dup.limit(index + length);
        dup.position(index);
        return dup.slice();
    }

}
