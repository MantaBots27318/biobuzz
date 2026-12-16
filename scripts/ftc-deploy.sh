#!/usr/bin/env bash
# ftc-deploy: send the team code to the robot over its Wi-Fi (Linux, NetworkManager).
#  1. Remember the current Wi-Fi, connect to the robot's Wi-Fi (any network with the team number in its name, or FTC-xxxx),
#     adb connect.
#     If a Control Hub is already plugged in by USB, the Wi-Fi steps are skipped.
#  2. If the hardware config (TeamCode/src/main/res) or TeamCode/build.gradle changed since the last full install
#     made by this script: full install. Otherwise: ask (Enter = Sloth hot reload, f = full install).
#  3. Stay on the robot Wi-Fi (for Panels) until Ctrl+C, then reconnect to the previous Wi-Fi.
# The team number and the team's standard robot password are asked on the first run and saved in .git/ (never
# committed). Passwords tried: that one,
# then the Control Hub default "password", then the script asks.

ROBOT_DEFAULT_PASSWORD='password'
ROBOT_ADB='192.168.43.1:5555'
DEFAULT_REPO="$HOME/Projects/biobuzz"

repo=$(git rev-parse --show-toplevel 2>/dev/null)
if [ -z "$repo" ] || [ ! -f "$repo/TeamCode/build.gradle" ]; then repo="$DEFAULT_REPO"; fi
cd "$repo" || { echo "Cannot find the repo at $repo"; exit 1; }
git_dir=$(git rev-parse --absolute-git-dir)
state_file="$git_dir/ftc-deploy-last-full-install"
password_file="$git_dir/ftc-deploy-team-password"
team_file="$git_dir/ftc-deploy-team-number"

say() { printf '\n\033[1;36m==> %s\033[0m\n' "$*"; }

prev_conn=""
robot_conn=""
used_wifi=false
on_robot=false

# Once on the robot Wi-Fi, never leave by itself: Panels and the Driver Hub logs may still be needed
hold() {
    if $on_robot; then
        say "Staying on the robot Wi-Fi (Panels: http://192.168.43.1:8001). Ctrl+C to go back to ${prev_conn:-your Wi-Fi}."
        while true; do sleep 3600; done
    fi
    exit "${1:-0}"
}
fail() { printf '\n\033[1;31mERROR: %s\033[0m\n' "$*"; hold 1; }

restore_wifi() {
    if $used_wifi; then
        adb disconnect "$ROBOT_ADB" >/dev/null 2>&1
        say "Leaving the robot Wi-Fi"
        [ -n "$robot_conn" ] && nmcli connection down id "$robot_conn" >/dev/null 2>&1
        if [ -n "$prev_conn" ]; then
            if nmcli connection up id "$prev_conn" >/dev/null 2>&1; then
                echo "Reconnected to $prev_conn"
            else
                echo "Could not reconnect to $prev_conn; the system will pick a network by itself"
            fi
        else
            echo "No previous Wi-Fi; the system will pick a network by itself"
        fi
    fi
}
trap restore_wifi EXIT
trap 'exit 130' INT TERM

usb_hub() { adb devices | awk 'NR>1 && $2=="device" && $1 !~ /:/ {print $1}' | head -1; }

if [ -n "$(usb_hub)" ]; then
    say "Control Hub found over USB ($(usb_hub)): skipping Wi-Fi"
else
    if [ ! -f "$team_file" ]; then
        say "First run on this laptop"
        read -rp "Team number, to find the robot Wi-Fi by name (Enter if none): " team_number
        team_number=$(printf '%s' "$team_number" | tr -cd '0-9')
        printf '%s' "$team_number" > "$team_file"
        echo "Saved in $team_file (delete that file to be asked again)."
    fi
    if [ ! -f "$password_file" ]; then
        read -rsp "The team's standard robot Wi-Fi password (Enter if there is none): " team_pw; echo
        (umask 077; printf '%s' "$team_pw" > "$password_file")
        echo "Saved in $password_file (delete that file to be asked again)."
    fi
    team_number=$(cat "$team_file")
    # Any network with our team number in its name (27318-B-RC...), and the Control Hub default name (FTC-xxxx)
    ROBOT_SSID_PATTERN='^FTC-'
    [ -n "$team_number" ] && ROBOT_SSID_PATTERN="$team_number|$ROBOT_SSID_PATTERN"
    passwords=()
    team_pw=$(cat "$password_file")
    [ -n "$team_pw" ] && passwords+=("$team_pw")
    [ "$team_pw" != "$ROBOT_DEFAULT_PASSWORD" ] && passwords+=("$ROBOT_DEFAULT_PASSWORD")

    wifi_dev=$(nmcli -t -f DEVICE,TYPE device | awk -F: '$2=="wifi"{print $1; exit}')
    [ -n "$wifi_dev" ] || fail "No Wi-Fi card found"
    prev_conn=$(nmcli -t -f NAME,TYPE,DEVICE connection show --active \
        | awk -F: -v d="$wifi_dev" '$2=="802-11-wireless" && $3==d {print $1; exit}')

    say "Looking for the robot Wi-Fi"
    robots=()
    for attempt in 1 2 3; do
        mapfile -t robots < <(nmcli -t -f SSID device wifi list --rescan yes 2>/dev/null \
            | grep -iE "$ROBOT_SSID_PATTERN" | sort -u)
        [ ${#robots[@]} -gt 0 ] && break
        echo "Not found yet (try $attempt of 3)..."
        sleep 3
    done
    if [ ${#robots[@]} -eq 0 ]; then
        echo "No robot Wi-Fi (${team_number:+name with $team_number or }FTC-...) found (is the robot on and done booting, ~1 min?). Every network in range:"
        mapfile -t robots < <(nmcli -t -f SSID device wifi list 2>/dev/null | grep -v '^$' | sort -u)
        [ ${#robots[@]} -gt 0 ] || fail "No Wi-Fi networks in range at all"
        for i in "${!robots[@]}"; do echo "  $((i + 1))) ${robots[$i]}"; done
        read -rp "Which one is the robot? [1-${#robots[@]}, Enter = quit] " pick
        [ -n "$pick" ] || { echo "Nothing sent."; exit 0; }
        [[ "$pick" =~ ^[0-9]+$ ]] && [ "$pick" -ge 1 ] && [ "$pick" -le ${#robots[@]} ] || fail "Invalid choice"
        ssid="${robots[$((pick - 1))]}"
    elif [ ${#robots[@]} -eq 1 ]; then
        ssid="${robots[0]}"
    else
        echo "Several robots found:"
        for i in "${!robots[@]}"; do echo "  $((i + 1))) ${robots[$i]}"; done
        read -rp "Which one? [1-${#robots[@]}] " pick
        [[ "$pick" =~ ^[0-9]+$ ]] && [ "$pick" -ge 1 ] && [ "$pick" -le ${#robots[@]} ] || fail "Invalid choice"
        ssid="${robots[$((pick - 1))]}"
    fi

    # A profile of our own, never auto-connected, so the laptop does not jump to the robot later by itself
    robot_conn="ftc-$ssid"
    try_password() {
        if nmcli -t -f NAME connection show | grep -qxF "$robot_conn"; then
            nmcli connection modify id "$robot_conn" wifi-sec.key-mgmt wpa-psk wifi-sec.psk "$1" \
                wifi-sec.psk-flags 0 connection.autoconnect no >/dev/null || return 1
        else
            nmcli connection add type wifi ifname "$wifi_dev" con-name "$robot_conn" ssid "$ssid" \
                wifi-sec.key-mgmt wpa-psk wifi-sec.psk "$1" wifi-sec.psk-flags 0 \
                connection.autoconnect no >/dev/null || return 1
        fi
        nmcli --wait 25 connection up id "$robot_conn" >/dev/null 2>&1
    }

    say "Connecting to $ssid${prev_conn:+ (was on $prev_conn)}"
    used_wifi=true
    connected=false
    for pw in "${passwords[@]}"; do
        echo "Trying password ${pw:0:1}*** ..."
        if try_password "$pw"; then connected=true; break; fi
    done
    while ! $connected; do
        echo "The usual passwords did not work for $ssid."
        read -rsp "Type the robot Wi-Fi password (Enter = give up): " pw; echo
        [ -n "$pw" ] || fail "Could not connect to $ssid"
        if try_password "$pw"; then connected=true; fi
    done
    on_robot=true
    echo "Connected to $ssid"

    # Right after joining, adb often lists the robot as "offline" for a few seconds: wait until it is
    # really "device", and start over (disconnect, connect) if it stays offline
    say "adb connect $ROBOT_ADB"
    ok=false
    for attempt in 1 2 3 4; do
        adb disconnect "$ROBOT_ADB" >/dev/null 2>&1
        adb connect "$ROBOT_ADB" >/dev/null 2>&1
        for wait in $(seq 1 10); do
            if [ "$(adb -s "$ROBOT_ADB" get-state 2>/dev/null)" = "device" ]; then ok=true; break 2; fi
            sleep 1
        done
        echo "Robot not ready over adb yet (try $attempt of 4)..."
    done
    $ok || fail "adb could not reach the robot at $ROBOT_ADB (it stayed offline)"
    echo "adb ready"
fi

config_hash() {
    find TeamCode/src/main/res TeamCode/build.gradle -type f -print0 | sort -z | xargs -0 sha256sum | sha256sum | cut -d' ' -f1
}
now_hash=$(config_hash)
last_hash=$(cat "$state_file" 2>/dev/null)

if [ -z "$last_hash" ]; then
    say "No full install recorded from this laptop yet: full install"
    mode=full
elif [ "$now_hash" != "$last_hash" ]; then
    say "Hardware config (res/) or build.gradle changed since the last full install: full install"
    mode=full
else
    echo
    read -rp "Config unchanged. [Enter] = hot reload (Sloth), f = full install, q = quit: " answer
    case "$answer" in
        f|F) mode=full ;;
        q|Q) echo "Nothing sent."; hold 0 ;;
        *) mode=sloth ;;
    esac
fi

if [ "$mode" = full ]; then
    say "Full install (~40 s)"
    if ./gradlew :TeamCode:removeSlothRemote installDebug; then
        echo "$now_hash" > "$state_file"
        say "Done: full install. Re-select the OpMode on the Driver Hub (the app restarted)."
    else
        fail "Full install failed (see above)"
    fi
else
    say "Hot reload (Sloth)"
    ./gradlew :TeamCode:deploySloth || fail "Hot reload failed (see above)"
    say "Done: hot reload. The new code loads when the current OpMode ends."
fi
hold 0
