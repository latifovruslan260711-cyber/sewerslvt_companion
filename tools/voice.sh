#!/bin/bash
# Озвучивает фразы женским нейроголосом во время сборки на GitHub
src=src/main/resources/assets/aicompanion/voice.txt
out=src/main/resources/assets/aicompanion/voice
mkdir -p "$out"
sudo apt-get install -y ffmpeg >/dev/null || (sudo apt-get update >/dev/null && sudo apt-get install -y ffmpeg >/dev/null)
pipx install edge-tts==7.4.2
i=0
while IFS= read -r line; do
  edge-tts --voice ru-RU-SvetlanaNeural --pitch=+30Hz --rate=+4% --text "$line" --write-media /tmp/v.mp3 </dev/null \
    && ffmpeg -nostdin -loglevel error -y -i /tmp/v.mp3 -ac 1 -c:a libvorbis "$out/$i.ogg" \
    || echo "::warning::Не озвучено: $line"
  i=$((i+1))
done < "$src"
echo "Голосовых файлов: $(ls "$out" | wc -l)"
exit 0
