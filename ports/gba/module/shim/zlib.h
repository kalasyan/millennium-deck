// Android 8's zlib has no uncompress2 (the engine's save slots use it).
#pragma once
#include_next <zlib.h>
#ifdef __ANDROID__
#include <string.h>
static inline int pack_uncompress2(Bytef *to, uLongf *size, const Bytef *from, uLong *used) {
    z_stream s;
    memset(&s, 0, sizeof s);
    s.next_in = (Bytef *)from, s.avail_in = (uInt)*used, s.next_out = to, s.avail_out = (uInt)*size;
    int rc = inflateInit(&s);
    if (rc != Z_OK)
        return rc;
    rc = inflate(&s, Z_FINISH);
    *used = s.total_in, *size = s.total_out;
    inflateEnd(&s);
    return rc == Z_STREAM_END ? Z_OK : rc == Z_OK ? Z_BUF_ERROR : rc;
}
#define uncompress2 pack_uncompress2
#endif
