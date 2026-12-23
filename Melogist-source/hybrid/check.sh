set -eu
cd "$(dirname "$0")/.."
D=shared/src/commonMain/kotlin/com/raza/melogist/shared
L=$D/api/lyrics
T=$(mktemp -d); trap 'rm -rf "$T"' EXIT
export LC_ALL=C.UTF-8
sed -n '1p;35,49p' "$D/model/Lyrics.kt" >"$T/Agent.kt"
sed -n '6p;8p;/^private const val TTML_PARAMETER_NS/,/^@Serializable/{ /^@Serializable/!p; }' "$L/BetterLyricsProvider.kt" >"$T/Ttml.kt"
echo 'private fun lyricsTranslationTargetLanguage()="en"
private fun lyricsTranslationLanguageMatches(a:String,b:String)=a==b' >>"$T/Ttml.kt"
K=${KOTLIN_HOME:?}; C=$K/lib/kotlinx-coroutines-core-jvm.jar
"$K/bin/kotlinc" -opt-in=kotlin.time.ExperimentalTime -J-Xmx460m -cp "$C" "$T"/*.kt "$L"/{HybridPolicy,LocalFormats,XmlParser,MlxBuilder}.kt hybrid/Check.kt -d "$T/check.jar"
java -cp "$T/check.jar:$C:$K/lib/kotlin-stdlib.jar" com.raza.melogist.shared.api.lyrics.CheckKt
