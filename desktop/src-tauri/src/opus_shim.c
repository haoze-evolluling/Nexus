/*
 * Small non-variadic wrappers around opus_encoder_ctl. Calling variadic C
 * functions directly from Rust is brittle across toolchains, so every setting
 * the desktop needs is exposed as a plain C function.
 */
#include <opus.h>

int nx_opus_set_bitrate(OpusEncoder *st, opus_int32 value) {
    return opus_encoder_ctl(st, OPUS_SET_BITRATE(value));
}

int nx_opus_set_inband_fec(OpusEncoder *st, opus_int32 value) {
    return opus_encoder_ctl(st, OPUS_SET_INBAND_FEC(value));
}

int nx_opus_set_dtx(OpusEncoder *st, opus_int32 value) {
    return opus_encoder_ctl(st, OPUS_SET_DTX(value));
}

int nx_opus_set_packet_loss(OpusEncoder *st, opus_int32 value) {
    return opus_encoder_ctl(st, OPUS_SET_PACKET_LOSS_PERC(value));
}

int nx_opus_decoder_reset(OpusDecoder *st) {
    return opus_decoder_ctl(st, OPUS_RESET_STATE);
}
