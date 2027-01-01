
import argparse
import shutil
import subprocess
import tempfile
import numpy as np
from pathlib import Path
from pydub import AudioSegment
from scipy.signal import butter, sosfilt
from tqdm import tqdm

try:
    import imageio_ffmpeg

    FFMPEG_EXE = imageio_ffmpeg.get_ffmpeg_exe()
except ImportError:
    FFMPEG_EXE = shutil.which("ffmpeg")

if FFMPEG_EXE:
    AudioSegment.converter = FFMPEG_EXE


def load_audio(input_path):
    """Load an OGG file, falling back to ffmpeg -> WAV if ffprobe is unavailable."""

    if shutil.which("ffprobe"):
        return AudioSegment.from_ogg(str(input_path))

    ffmpeg = FFMPEG_EXE or "ffmpeg"

    with tempfile.TemporaryDirectory() as temp_dir:
        wav_path = Path(temp_dir) / "input.wav"

        subprocess.run(
            [
                ffmpeg,
                "-y",
                "-i", str(input_path),
                "-vn",
                "-acodec", "pcm_s16le",
                str(wav_path)
            ],
            check=True,
            stdout=subprocess.DEVNULL,
            stderr=subprocess.DEVNULL
        )

        return AudioSegment.from_wav(str(wav_path))

def apply_lowpass(audio, cutoff):
    """Apply a low-pass Butterworth filter."""

    samples = np.array(audio.get_array_of_samples())

    if audio.channels > 1:
        samples = samples.reshape((-1, audio.channels))

    sample_rate = audio.frame_rate

    sos = butter(
        4,
        cutoff,
        btype="lowpass",
        fs=sample_rate,
        output="sos"
    )

    filtered = sosfilt(sos, samples, axis=0)

    filtered = np.clip(np.rint(filtered), -32768, 32767).astype(np.int16)

    return AudioSegment(
        filtered.tobytes(),
        frame_rate=sample_rate,
        sample_width=2,
        channels=audio.channels
    )

def apply_reverb(audio, delay_ms, decay, repeats):
    """Add a simple multi-tap delay reverb."""

    samples = np.array(
        audio.get_array_of_samples(),
        dtype=np.float64
    )

    if audio.channels > 1:
        samples = samples.reshape((-1, audio.channels))

    output = samples.copy()

    delay_samples = int(
        audio.frame_rate * delay_ms / 1000
    )

    for repeat in range(1, repeats + 1):
        delay = delay_samples * repeat
        attenuation = decay ** repeat

        if delay < len(samples):
            output[delay:] += samples[:-delay] * attenuation

    peak = np.max(np.abs(output))

    if peak > 32767:
        output *= 32767 / peak

    output = np.clip(output, -32768, 32767)

    return AudioSegment(
        output.astype(np.int16).tobytes(),
        frame_rate=audio.frame_rate,
        sample_width=2,
        channels=audio.channels
    )

def process_audio(input_path, output_path, args):
    """Load, process and export one audio file."""

    audio = load_audio(input_path)

    if audio.channels != 1:
        print(
            f"\nWARNING: {input_path.name} has "
            f"{audio.channels} channels. Converting to mono."
        )

        audio = audio.set_channels(1)

    audio = apply_lowpass(audio, args.lowpass)

    audio = apply_reverb(
        audio,
        args.reverb_delay,
        args.reverb_decay,
        args.reverb_repeats
    )

    audio = audio.set_channels(1)

    audio.export(
        str(output_path),
        format="ogg",
        codec="libvorbis",
        parameters=["-q:a", str(args.ogg_quality)]
    )

def parse_arguments():

    parser = argparse.ArgumentParser(
        description="Convert _near.ogg files into distant _far.ogg files."
    )

    parser.add_argument(
        "-d", "--directory",
        type=str,
        default="audio",
        help="Target directory relative to the script (default: audio)"
    )

    parser.add_argument(
        "--lowpass",
        type=float,
        default=2500,
        help="Low-pass filter cutoff frequency in Hz (default: 2500)"
    )

    parser.add_argument(
        "--reverb-delay",
        type=float,
        default=70,
        help="Reverb delay between reflections in ms (default: 70)"
    )

    parser.add_argument(
        "--reverb-decay",
        type=float,
        default=0.35,
        help="Reverb decay factor (default: 0.35)"
    )

    parser.add_argument(
        "--reverb-repeats",
        type=int,
        default=5,
        help="Number of reverb reflections (default: 5)"
    )

    parser.add_argument(
        "--ogg-quality",
        type=float,
        default=5,
        help="OGG Vorbis quality, between 0 and 10 (default: 5)"
    )

    return parser.parse_args()

def main():

    args = parse_arguments()

    script_directory = Path(__file__).resolve().parent
    target_directory = script_directory / args.directory

    if not target_directory.is_dir():
        print(f"ERROR: Directory not found: {target_directory}")
        return

    if not 0 <= args.ogg_quality <= 10:
        print("ERROR: OGG quality must be between 0 and 10.")
        return

    if not 0 < args.reverb_decay < 1:
        print("ERROR: Reverb decay must be between 0 and 1.")
        return

    if args.reverb_delay <= 0 or args.reverb_repeats < 0:
        print("ERROR: Reverb delay must be positive and repeats non-negative.")
        return

    if args.lowpass <= 0:
        print("ERROR: Low-pass cutoff must be positive.")
        return

    files = list(target_directory.glob("*_near.ogg"))

    if not files:
        print("No files ending in _near.ogg were found.")
        return

    print(f"Found {len(files)} audio files.")
    print(f"Processing directory: {target_directory}\n")

    for input_path in tqdm(
        files,
        desc="Processing audio",
        unit="file"
    ):

        output_name = input_path.name.replace(
            "_near.ogg",
            "_far.ogg"
        )

        output_path = input_path.parent / output_name

        if output_path.exists():
            continue

        try:
            process_audio(input_path, output_path, args)

        except Exception as e:
            print(f"\nERROR processing {input_path.name}: {e}")

    print("\nProcessing complete!")

if __name__ == "__main__":
    main()
