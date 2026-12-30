#!/system/bin/sh
# The factory font, for the app: to show it, and to fit others to its line height and width (it is covered while another is set).
mkdir -p stock
/system/xbin/nemesis livepatch stock /system/fonts/Mobis-Regular.ttf "$PWD/stock/Regular.ttf" || cp /system/fonts/Mobis-Regular.ttf stock/Regular.ttf || exit 1
chmod 755 stock
chmod 644 stock/Regular.ttf
