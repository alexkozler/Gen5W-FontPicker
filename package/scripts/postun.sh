#!/system/bin/sh
rm -r /dev/fontpicker 2>/dev/null
# The fonts and the choice go with the package. An update takes the old version off this way too, and keeps them
# (NEMESIS has the old version's folder set aside then, and says so in this file).
[ -e /data/nemesis/apps/.font-picker.old.for ] || rm -r /data/fontpicker 2>/dev/null
exit 0
