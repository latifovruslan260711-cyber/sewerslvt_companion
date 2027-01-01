package com.example.aicompanion;

import javazoom.jl.decoder.Bitstream;
import javazoom.jl.decoder.Decoder;
import javazoom.jl.decoder.Header;
import javazoom.jl.decoder.SampleBuffer;
import net.minecraft.client.Minecraft;
import org.lwjgl.openal.AL10;
import org.lwjgl.openal.AL11;
import org.lwjgl.stb.STBVorbis;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.system.libc.LibCStdlib;

import java.io.ByteArrayInputStream;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.nio.IntBuffer;
import java.nio.ShortBuffer;
import java.util.concurrent.CompletableFuture;

// проигрыватель одного .ogg файла через OpenAL
class Audio {
    private int source, buffer, request;
    float length;
    boolean loading, failed;
    int gain = 100;

    interface Bytes {
        byte[] read() throws Exception;
    }

    void play(Bytes file) {
        stop();
        loading = true;
        int mine = ++request;
        CompletableFuture.runAsync(() -> {
            ShortBuffer pcm = null;
            int channels = 0, rate = 0;
            ByteBuffer data = null;
            boolean mp3 = false;
            try (MemoryStack stack = MemoryStack.stackPush()) {
                byte[] bytes = file.read();
                mp3 = !(bytes.length > 4 && bytes[0] == 'O' && bytes[1] == 'g' && bytes[2] == 'g');
                if (mp3) {
                    var stream = new Bitstream(new ByteArrayInputStream(bytes));
                    var decoder = new Decoder();
                    short[] all = new short[1 << 20];
                    int size = 0;
                    for (Header header; (header = stream.readFrame()) != null; stream.closeFrame()) {
                        SampleBuffer frame = (SampleBuffer) decoder.decodeFrame(header, stream);
                        int length = frame.getBufferLength();
                        if (size + length > all.length) all = Arrays.copyOf(all, all.length * 2);
                        System.arraycopy(frame.getBuffer(), 0, all, size, length);
                        size += length;
                        channels = frame.getChannelCount();
                        rate = frame.getSampleFrequency();
                    }
                    if (size > 0) {
                        pcm = MemoryUtil.memAllocShort(size);
                        pcm.put(all, 0, size).flip();
                    }
                } else {
                    data = MemoryUtil.memAlloc(bytes.length);
                    data.put(bytes).flip();
                    IntBuffer c = stack.mallocInt(1), r = stack.mallocInt(1);
                    pcm = STBVorbis.stb_vorbis_decode_memory(data, c, r);
                    channels = c.get(0);
                    rate = r.get(0);
                }
            } catch (Exception ignored) {
            } finally {
                if (data != null) MemoryUtil.memFree(data);
            }
            ShortBuffer decoded = pcm;
            int ch = channels, hz = rate;
            boolean ownMemory = mp3;
            Minecraft.getInstance().execute(() -> start(mine, decoded, ch, hz, ownMemory));
        });
    }

    private void start(int mine, ShortBuffer pcm, int channels, int rate, boolean ownMemory) {
        if (mine == request) {
            loading = false;
            failed = pcm == null;
            if (pcm != null) {
                length = pcm.limit() / (float) (channels * rate);
                source = AL10.alGenSources();
                buffer = AL10.alGenBuffers();
                AL10.alBufferData(buffer, channels == 1 ? AL10.AL_FORMAT_MONO16 : AL10.AL_FORMAT_STEREO16, pcm, rate);
                AL10.alSourcei(source, AL10.AL_BUFFER, buffer);
                AL10.alSourcei(source, AL10.AL_SOURCE_RELATIVE, AL10.AL_TRUE);
                AL10.alSourcef(source, AL10.AL_GAIN, gain / 100f);
                AL10.alSourcePlay(source);
            }
        }
        if (pcm == null) return;
        if (ownMemory) MemoryUtil.memFree(pcm);
        else LibCStdlib.free(pcm);
    }

    private int state() {
        return source != 0 && AL10.alIsSource(source) ? AL10.alGetSourcei(source, AL10.AL_SOURCE_STATE) : AL10.AL_STOPPED;
    }

    boolean playing() { return state() == AL10.AL_PLAYING; }
    boolean paused() { return state() == AL10.AL_PAUSED; }

    void toggle() {
        if (playing()) AL10.alSourcePause(source);
        else if (paused()) AL10.alSourcePlay(source);
    }

    void volume(int percent) {
        if (state() != AL10.AL_STOPPED) AL10.alSourcef(source, AL10.AL_GAIN, percent / 100f);
    }

    float position() {
        return state() == AL10.AL_STOPPED ? 0 : AL10.alGetSourcef(source, AL11.AL_SEC_OFFSET);
    }

    void seek(float part) {
        if (state() != AL10.AL_STOPPED) AL10.alSourcef(source, AL11.AL_SEC_OFFSET, part * length * 0.99f);
    }

    void stop() {
        request++;
        loading = false;
        if (source != 0 && AL10.alIsSource(source)) {
            AL10.alSourceStop(source);
            AL10.alDeleteSources(source);
            AL10.alDeleteBuffers(buffer);
        }
        source = 0;
    }
}
