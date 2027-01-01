#!/bin/bash
# Озвучивает фразы женским голосом во время сборки на GitHub.
# Сначала нейроголос Microsoft, если он не отвечает — голос Google.
src=src/main/resources/assets/aicompanion/voice.txt
out=src/main/resources/assets/aicompanion/voice
mkdir -p "$out"
# ответы из разговоров тоже озвучиваются
awk -F'|' '{print $NF}' "$(dirname "$src")/chat.txt" | tr '^' '\n' | sed 's/{.*//; s/ *$//' | grep . >> "$src"
command -v ffmpeg >/dev/null || (sudo apt-get update && sudo apt-get install -y ffmpeg) >/dev/null
pipx install edge-tts==7.4.2
pipx install gTTS==2.5.4

edge() {
  timeout 15 edge-tts --voice ru-RU-SvetlanaNeural --pitch=+30Hz --rate=+4% --text "$1" --write-media /tmp/v.mp3 </dev/null 2>/tmp/err.txt
}
google() {
  timeout 15 gtts-cli "$1" -l ru -o /tmp/v.mp3 </dev/null 2>/tmp/err.txt
}

engine=edge
start=$SECONDS
# если нейроголос отвечает медленно, берём быстрый запасной
if ! edge "Привет" || [ $((SECONDS - start)) -gt 8 ]; then
  echo "::warning::Голос Microsoft не отвечает: $(tail -n 1 /tmp/err.txt)"
  engine=google
fi

# одна фраза: номер строки и текст
synth() {
  local mp3=/tmp/v$1.mp3 err=/tmp/err$1.txt filter=anull
  if [ "$engine" = edge ] && timeout 15 edge-tts --voice ru-RU-SvetlanaNeural --pitch=+30Hz --rate=+4% --text "$2" --write-media "$mp3" </dev/null 2>"$err"; then
    :
  elif timeout 15 gtts-cli "$2" -l ru -o "$mp3" </dev/null 2>"$err"; then
    filter=aresample=24000,asetrate=26900,aresample=24000
  else
    echo "::warning::Не озвучено: $2 ($(tail -n 1 "$err"))"
    return
  fi
  ffmpeg -nostdin -loglevel error -y -i "$mp3" -af "$filter" -ac 1 -c:a libvorbis "$out/$1.ogg"
}

i=0
while IFS= read -r line; do
  synth "$i" "$line" &
  i=$((i+1))
  if [ $((i % 12)) -eq 0 ]; then wait; fi
done < "$src"
wait
count=$(ls "$out" | wc -l)
echo "::notice::Озвучено фраз: $count из $i (движок: $engine)"
exit 0
