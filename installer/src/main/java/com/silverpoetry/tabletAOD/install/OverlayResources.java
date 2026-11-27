package com.silverpoetry.tabletAOD.install;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

final class OverlayResources {
    private static final String DOZE_SERVICE = "com.android.systemui/com.android.keyguard.doze.MiuiDozeService";
    private static final int TABLE = 0x0002;
    private static final int STRING_POOL = 0x0001;
    private static final int PACKAGE = 0x0200;
    private static final int TYPE = 0x0201;
    private static final int TYPE_STRING = 0x03;
    private static final int TYPE_BOOLEAN = 0x12;
    private static final int FLAG_UTF8 = 0x100;
    private static final int FLAG_SORTED = 0x01;
    private static final int FLAG_SPARSE = 0x01;
    private static final int FLAG_OFFSET16 = 0x02;
    private static final int FLAG_COMPLEX = 0x01;
    private static final int FLAG_COMPACT = 0x08;

    static byte[] enableAod(byte[] contents) {
        ByteBuffer table = littleEndian(contents.clone());
        if (unsignedShort(table, 0) != TABLE || table.getInt(4) != contents.length) {
            throw new IllegalArgumentException("Invalid Android resource table");
        }
        int strings = headerSize(table, 0);
        if (unsignedShort(table, strings) != STRING_POOL) {
            throw new IllegalArgumentException("Missing Android resource string pool");
        }
        StringPool values = new StringPool(table, strings);
        boolean appendComponent = false;
        for (int pkg = endOf(table, strings, table.limit()); pkg < table.limit();
             pkg = endOf(table, pkg, table.limit())) {
            if (unsignedShort(table, pkg) != PACKAGE) continue;
            StringPool names = new StringPool(table, pkg + table.getInt(pkg + 276));
            int availableKey = names.indexOf("config_dozeAlwaysOnDisplayAvailable");
            int componentKey = names.indexOf("config_dozeComponent");
            int packageEnd = endOf(table, pkg, table.limit());
            for (int type = pkg + headerSize(table, pkg); type < packageEnd;
                 type = endOf(table, type, packageEnd)) {
                if (unsignedShort(table, type) != TYPE) continue;
                int typeEnd = endOf(table, type, packageEnd);
                int entryOffsets = type + headerSize(table, type);
                int entryCount = table.getInt(type + 12);
                int entries = type + table.getInt(type + 16);
                int flags = Byte.toUnsignedInt(table.get(type + 9));
                int offsetSize = (flags & FLAG_OFFSET16) != 0 && (flags & FLAG_SPARSE) == 0 ? 2 : 4;
                if (entryCount < 0 || entries < entryOffsets || entries > typeEnd
                        || entryCount > (entries - entryOffsets) / offsetSize) {
                    throw new IllegalArgumentException("Invalid resource entries");
                }
                for (int i = 0; i < entryCount; i++) {
                    int offset = entryOffset(table, entryOffsets + i * offsetSize, flags);
                    if (offset == -1) continue;
                    int entry = entries + offset;
                    if (entry < entries || entry > typeEnd - 8) {
                        throw new IllegalArgumentException("Invalid resource entry offset");
                    }
                    int entryFlags = unsignedShort(table, entry + 2);
                    boolean compact = (entryFlags & FLAG_COMPACT) != 0;
                    int key = compact ? unsignedShort(table, entry) : table.getInt(entry + 4);
                    if (key != availableKey && key != componentKey) continue;
                    if ((entryFlags & FLAG_COMPLEX) != 0) continue;
                    int value = compact ? entry : entry + unsignedShort(table, entry);
                    if (value < entry || value > typeEnd - 8) {
                        throw new IllegalArgumentException("Invalid resource value offset");
                    }
                    int dataType = compact ? entryFlags >>> 8 : Byte.toUnsignedInt(table.get(value + 3));
                    if (key == availableKey && dataType == TYPE_BOOLEAN) {
                        table.putInt(value + 4, -1);
                    }
                    if (key == componentKey && dataType == TYPE_STRING) {
                        if (values.get(table.getInt(value + 4)).isEmpty()) {
                            table.putInt(value + 4, values.count);
                            appendComponent = true;
                        }
                    }
                }
            }
        }
        if (!appendComponent) return table.array();
        byte[] pool = values.append(DOZE_SERVICE);
        int oldEnd = endOf(table, strings, table.limit());
        byte[] result = new byte[table.limit() + pool.length - (oldEnd - strings)];
        System.arraycopy(table.array(), 0, result, 0, strings);
        System.arraycopy(pool, 0, result, strings, pool.length);
        System.arraycopy(table.array(), oldEnd, result, strings + pool.length, table.limit() - oldEnd);
        littleEndian(result).putInt(4, result.length);
        return result;
    }

    private static int entryOffset(ByteBuffer data, int slot, int flags) {
        if ((flags & FLAG_SPARSE) != 0) return unsignedShort(data, slot + 2) * 4;
        if ((flags & FLAG_OFFSET16) != 0) {
            int offset = unsignedShort(data, slot);
            return offset == 0xffff ? -1 : offset * 4;
        }
        return data.getInt(slot);
    }

    private static ByteBuffer littleEndian(byte[] data) {
        return ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN);
    }

    private static int unsignedShort(ByteBuffer data, int offset) {
        return Short.toUnsignedInt(data.getShort(offset));
    }

    private static int headerSize(ByteBuffer data, int offset) {
        return unsignedShort(data, offset + 2);
    }

    private static int endOf(ByteBuffer data, int offset, int limit) {
        int size = data.getInt(offset + 4);
        if (size < 8 || size < headerSize(data, offset) || size > limit - offset) {
            throw new IllegalArgumentException("Invalid resource chunk length");
        }
        return offset + size;
    }

    private static final class StringPool {
        final ByteBuffer data;
        final int length;
        final int header;
        final int count;
        final int strings;
        final int styles;
        final boolean utf8;

        StringPool(ByteBuffer table, int start) {
            if (unsignedShort(table, start) != STRING_POOL) {
                throw new IllegalArgumentException("Invalid resource string pool");
            }
            length = endOf(table, start, table.limit()) - start;
            header = headerSize(table, start);
            data = littleEndian(Arrays.copyOfRange(table.array(), start, start + length));
            count = data.getInt(8);
            strings = data.getInt(20);
            styles = data.getInt(24);
            utf8 = (data.getInt(16) & FLAG_UTF8) != 0;
        }

        int indexOf(String name) {
            for (int i = 0; i < count; i++) {
                if (name.equals(get(i))) return i;
            }
            return -1;
        }

        String get(int index) {
            if (index < 0 || index >= count) throw new IllegalArgumentException("Invalid resource string index");
            int start = strings + data.getInt(header + index * 4);
            if (utf8) {
                int size = start + ((data.get(start) & 0x80) == 0 ? 1 : 2);
                int bytes = Byte.toUnsignedInt(data.get(size++));
                if ((bytes & 0x80) != 0) bytes = ((bytes & 0x7f) << 8) | Byte.toUnsignedInt(data.get(size++));
                return new String(data.array(), size, bytes, StandardCharsets.UTF_8);
            }
            int chars = unsignedShort(data, start);
            start += 2;
            if ((chars & 0x8000) != 0) {
                chars = ((chars & 0x7fff) << 16) | unsignedShort(data, start);
                start += 2;
            }
            return new String(data.array(), start, chars * 2, StandardCharsets.UTF_16LE);
        }

        byte[] append(String value) {
            byte[] encoded = value.getBytes(utf8 ? StandardCharsets.UTF_8 : StandardCharsets.UTF_16LE);
            // The stock service name uses ASCII and fits the short length prefixes.
            int stringEnd = styles == 0 ? length : styles;
            int valueSize = encoded.length + (utf8 ? 3 : 4);
            int paddedSize = (valueSize + 3) & ~3;
            ByteBuffer output = littleEndian(new byte[length + 4 + paddedSize]);
            int offsetsEnd = header + count * 4;
            output.put(data.array(), 0, offsetsEnd);
            output.putInt(stringEnd - strings);
            output.put(data.array(), offsetsEnd, stringEnd - offsetsEnd);
            if (utf8) output.put((byte) value.length()).put((byte) encoded.length);
            else output.putShort((short) value.length());
            output.put(encoded);
            output.position(stringEnd + 4 + paddedSize);
            output.put(data.array(), stringEnd, length - stringEnd);
            output.putInt(4, output.capacity());
            output.putInt(8, count + 1);
            output.putInt(16, data.getInt(16) & ~FLAG_SORTED);
            output.putInt(20, strings + 4);
            if (styles != 0) output.putInt(24, styles + 4 + paddedSize);
            return output.array();
        }
    }
}
