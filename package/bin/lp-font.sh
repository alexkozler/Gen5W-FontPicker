#!/system/bin/sh
# LivePatch tool: lp-font.sh face <which> <in> <out>        the car's font file becomes the chosen font: Regular, Bold or Home
#                 lp-font.sh list <in> <out>                every plain font name leads to that file
#                 lp-font.sh backup <in> <out>              Roboto draws what the chosen font lacks
# No font chosen: 10, the factory's file stays. The app writes the choice (Mine.java): the font files, then "on" with their
# md5s. input= in NEMESIS.data names them. Home is there on a Kia only: the font as its home screen needs it, in the place of a
# font file nothing uses any more once every plain name leads to the chosen font.
S=/data/fontpicker/set
mode=$1; face=$2
while [ $# -gt 2 ]; do shift; done
in=$1; out=$2
[ -f $S/on ] || exit 10

read -r regular bold home < $S/on

case $mode in
face)
    case $face in Regular) want=$regular;; Bold) want=$bold;; Home) want=${home:-none};; esac
    [ $want = none ] && exit 10
    set -- $(md5 $S/$face.ttf 2>/dev/null)
    [ "$1" = "$want" ] || { echo "the chosen font's $face file is damaged: the factory font stays"; exit 10; }
    cp $S/$face.ttf "$out" && exit 0
    echo "could not write $out"
    exit 1
    ;;
list)
    # Families made of the factory's plain fonts become one, in the first place, where Android takes its default from.
    # Serif, monospace and any other stay as they are.
    names= rest= fam= plain= skip=
    while IFS= read -r l || [ -n "$l" ]; do
        [ -n "$skip" ] && case $l in *'-->'*) skip= l=${l#*'-->'};; *) continue;; esac
        case $l in
        *'<!--'*'-->'*) l=${l%%'<!--'*}${l##*'-->'};;
        *'<!--'*) l=${l%%'<!--'*} skip=1;;
        esac
        case $l in
        *'<family>'*) fam=$l plain= own=;;
        *'</family>'*)
            if [ -n "$plain" ]; then names=$names$own; else rest="$rest$fam
$l
"; fi
            fam=;;
        *)
            [ -n "$fam" ] || continue
            fam="$fam
$l"
            case $l in
            *'<name>'*) own="$own$l
";;
            *'>Roboto'*|*'>Mobis-'*|*'>DroidSans.ttf<'*|*'>DroidSans-Bold.ttf<'*) plain=1;;
            esac;;
        esac
    done < "$in"
    case $names in
    *'>sans-serif<'*'>devicedefault<'*|*'>devicedefault<'*'>sans-serif<'*) ;;
    *) echo "this firmware's font list is not one Font Picker knows"; exit 1;;
    esac
    # the name Kia's home screen and home settings ask for: files/porter adds that to them
    set -- $(md5 $S/Home.ttf 2>/dev/null)
    [ -n "$home" ] && [ "$1" = "$home" ] && home="    <family><nameset><name>fontpicker-home</name></nameset><fileset><file>Roboto-ThinItalic.ttf</file></fileset></family>
" || home=
    print -r -- "<?xml version=\"1.0\" encoding=\"utf-8\"?>
<familyset>
    <family>
        <nameset>
$names        </nameset>
        <fileset>
            <file>Mobis-Regular.ttf</file>
            <file>Mobis-Bold.ttf</file>
        </fileset>
    </family>
$home$rest</familyset>" > "$out"
    ;;
backup)
    family="    <family><fileset><file>Roboto-Regular.ttf</file><file>Roboto-Bold.ttf</file></fileset></family>"
    while IFS= read -r l || [ -n "$l" ]; do
        print -r -- "$l"
        case $l in *'<familyset>'*) print -r -- "$family"; family=;; esac
    done < "$in" > "$out"
    [ -z "$family" ] || { echo "this firmware's backup font list is not one Font Picker knows"; exit 1; }
    ;;
*) echo "lp-font.sh: $mode?"; exit 1;;
esac
# whole, or the storage was full
grep -q "</familyset>" "$out" || { echo "could not write $out"; exit 1; }
