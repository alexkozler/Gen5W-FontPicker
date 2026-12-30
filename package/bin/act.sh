#!/system/bin/sh
# Run by the app through NEMESIS's root channel.
#   act.sh apply     has LivePatch build the files for the choice, as a job in NEMESIS's queue: they are used from the next
#                    restart, which NEMESIS asks about when the job is done. Prints "queued <number>".
#   act.sh open      the app's folders, there and the app's own (each install of an app gets a new user). Prints the md5 of
#                    the regular font file from the next restart on, or "factory"
#   act.sh clear     a failed job of ours leaves the queue (the Manager's Remove would uninstall the package)
id=font-picker
N=/system/xbin/nemesis
Q=/data/nemesis/queue
L=/data/nemesis/livepatch
F=/system/fonts/Mobis-Regular.ttf
D=/data/fontpicker # not in the app's own folder: an update of the package empties that one
R=/dev/fontpicker  # in memory, until the unit is off: what is only looked at is never written to the storage

# our repair job in the queue, if any: seq and state
job() {
    seq= state=
    for f in $Q/*.job; do
        [ -s "$f" ] && grep -q "^action=repair" "$f" && grep -q "^id=$id\$" "$f" || continue
        seq=${f##*/} seq=${seq%.job}
        while IFS== read -r k v; do [ "$k" = state ] && state=$v; done < "$f"
        return 0
    done
    return 1
}

case $1 in
apply)
    if job; then
        case $state in
        queued) print "queued $seq"; exit 0;;
        running) print "NEMESIS is still working on the last change"; exit 1;;
        esac
        rm $Q/$seq.job $Q/$seq.out 2>/dev/null
    fi
    out=$($N queue repair $id 2>&1)
    case $out in
    queued*) print -r -- "$out"; exit 0;;
    *usage:*) ;; # a NEMESIS without that command (1.18): the job file is written here, and resume starts it
    *) print -r -- "${out:-NEMESIS did not answer}"; exit 1;;
    esac
    typeset -Z8 n
    last=0
    for f in $Q/*.job; do
        f=${f##*/} f=${f%.job}
        case $f in *[!0-9]*) continue;; esac
        f=${f##+(0)}
        [ ${f:-0} -gt $last ] && last=$f
    done
    while :; do
        last=$((last + 1)) n=$last
        (set -C; : > $Q/$n.job) 2>/dev/null && break # taken by nobody else
        [ -e $Q/$n.job ] || { print "no room for a job in NEMESIS's queue"; exit 1; }
    done
    print -r -- "action=repair
id=$id
name=Font Picker
risk=0
state=interrupted
rc=0" > $Q/$n.job.tmp && chmod 644 $Q/$n.job.tmp && mv $Q/$n.job.tmp $Q/$n.job
    out=$($N queue resume $n 2>&1) || { rm $Q/$n.job; print -r -- "${out:-NEMESIS did not take the job}"; exit 1; }
    print "queued $n"
    ;;
open)
    mkdir -p $D/fonts $D/set $R/names $R/samples
    chmod 755 $D $R; chmod 700 $D/fonts $D/set $R/names $R/samples # (nobody else puts a font in there)
    set -- $(ls -ld /data/data/com.fontpicker.app)
    app=$2
    set -- $(ls -ld $D/set)
    [ "$2" = "$app" ] || chown $app:$app $D $D/* $D/*/* $D/*/*/* 2>/dev/null
    set -- $(ls -ld $R/names)
    [ "$2" = "$app" ] || chown $app:$app $R $R/* $R/*/* $R/*/*/* 2>/dev/null
    while read -r t out stock md5 rest; do
        [ "$t" = $F ] || continue
        set -- $(md5 "$out")
        [ "$1" = "$md5" ] || break # damaged: LivePatch leaves it off
        print -r -- "$md5"
        exit 0
    done < $L/table
    print factory
    ;;
clear)
    job && [ "$state" = failed ] && rm $Q/$seq.job $Q/$seq.out 2>/dev/null
    exit 0
    ;;
*) print "act.sh: $1?"; exit 1;;
esac
