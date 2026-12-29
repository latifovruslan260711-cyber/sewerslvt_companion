#!/bin/bash
# Озвучивает фразы женским голосом во время сборки на GitHub.
# Сначала нейроголос Microsoft, если он не отвечает — голос Google.
src=src/main/resources/assets/aicompanion/voice.txt
out=src/main/resources/assets/aicompanion/voice
mkdir -p "$out"
command -v ffmpeg >/dev/null || (sudo apt-get update && sudo apt-get install -y ffmpeg) >/dev/null
pipx install edge-tts==7.4.2
pipx install gTTS==2.5.4

edge() {
  timeout 30 edge-tts --voice ru-RU-SvetlanaNeural --pitch=+30Hz --rate=+4% --text "$1" --write-media /tmp/v.mp3 </dev/null 2>/tmp/err.txt
}
google() {
  timeout 30 gtts-cli "$1" -l ru -o /tmp/v.mp3 </dev/null 2>/tmp/err.txt
}

engine=edge
if ! edge "Привет"; then
  echo "::warning::Голос Microsoft не отвечает: $(tail -n 1 /tmp/err.txt)"
  engine=google
fi

i=0
while IFS= read -r line; do
  rm -f /tmp/v.mp3
  filter=anull
  if [ "$engine" = edge ] && edge "$line"; then
    :
  elif google "$line"; then
    # голос Google делаем чуть выше
    filter=aresample=24000,asetrate=26900,aresample=24000
  else
    echo "::warning::Не озвучено: $line ($(tail -n 1 /tmp/err.txt))"
    i=$((i+1))
    continue
  fi
  ffmpeg -nostdin -loglevel error -y -i /tmp/v.mp3 -af "$filter" -ac 1 -c:a libvorbis "$out/$i.ogg"
  i=$((i+1))
done < "$src"
count=$(ls "$out" | wc -l)
echo "::notice::Озвучено фраз: $count из $i (движок: $engine)"
exit 0
