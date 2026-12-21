package io.github.hakami55.x2patcher;

import static io.github.hakami55.x2patcher.Mapping.*;

import android.app.*;
import android.content.*;
import android.graphics.drawable.GradientDrawable;
import android.hardware.usb.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.nio.ByteBuffer;
import java.util.*;
import java.util.concurrent.TimeoutException;

public final class RearButtonsActivity extends Activity {
  static final int ink = 0xff112e3f, teal = 0xff006b62, muted = 0xff4a606b;
  final String action = "io.github.hakami55.x2patcher.MAPPER_USB";
  UsbManager usb;
  UsbDevice device;
  LinearLayout page;
  TextView status, live;
  TextView[] current = new TextView[2];
  Button[] edit = new Button[2], restore = new Button[2];
  int[] state;
  Button read, monitor;
  volatile boolean stop;
  boolean running, testing, waiting;

  int dp(int d) {
    return Math.round(d * getResources().getDisplayMetrics().density);
  }

  LinearLayout box(LinearLayout parent, boolean row) {
    LinearLayout b = new LinearLayout(this);
    b.setOrientation(row ? 0 : 1);
    if (parent != null) parent.addView(b, -1, -2);
    return b;
  }

  GradientDrawable bg(int color) {
    GradientDrawable g = new GradientDrawable();
    g.setColor(color);
    g.setCornerRadius(dp(14));
    return g;
  }

  LinearLayout card() {
    LinearLayout b = box(null, false);
    b.setPadding(dp(16), dp(12), dp(16), dp(12));
    b.setBackground(bg(-1));
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
    lp.topMargin = dp(12);
    page.addView(b, lp);
    return b;
  }

  TextView text(LinearLayout b, String s, int size, int color) {
    TextView t = new TextView(this);
    t.setTextSize(size);
    t.setTextColor(color);
    t.setText(s);
    t.setPadding(0, dp(3), 0, dp(4));
    b.addView(t, -1, -2);
    return t;
  }

  Button button(LinearLayout parent, String name, boolean primary, Runnable task) {
    Button t = new Button(this);
    t.setText(name);
    t.setAllCaps(false);
    t.setTextSize(15);
    t.setTextColor(primary ? -1 : teal);
    t.setBackground(bg(primary ? teal : 0xffe6f4f1));
    t.setMinHeight(dp(48));
    t.setPadding(dp(6), dp(6), dp(6), dp(6));
    boolean row = parent.getOrientation() == 0;
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(row ? 0 : -1, -2, row ? 1 : 0);
    lp.topMargin = dp(8);
    if (row && parent.getChildCount() > 0) lp.leftMargin = dp(8);
    parent.addView(t, lp);
    t.setOnClickListener(v -> task.run());
    return t;
  }

  void enable(Button b, boolean yes) {
    b.setEnabled(yes);
    b.setAlpha(yes ? 1 : .45f);
  }

  // X2 devices share a USB serial. Keep undo data only for this connection.
  final int[] previous = {-1, -1};

  void render() {
    boolean idle = !running && !waiting;
    enable(read, idle);
    enable(monitor, testing || idle && state != null);
    monitor.setText(testing ? "Stop test" : "Start 30-second test");
    for (int i = 0; i < 2; i++) {
      current[i].setText("M" + (i + 1) + "    " + (state == null ? "—" : describe(state[i])));
      enable(edit[i], idle && state != null);
      enable(restore[i], idle && state != null && previous[i] >= 0);
    }
  }

  final BroadcastReceiver receiver =
      new BroadcastReceiver() {
        public void onReceive(Context c, Intent it) {
          if (UsbManager.ACTION_USB_DEVICE_DETACHED.equals(it.getAction())) {
            UsbDevice gone = it.getParcelableExtra(UsbManager.EXTRA_DEVICE);
            if (device != null && device.equals(gone)) {
              stop = true;
              Arrays.fill(previous, -1);
              state = null;
              waiting = false;
              device = null;
              status.setText("Disconnected. Connect the X2 and read again.");
              render();
            }
          } else if (waiting) {
            waiting = false;
            render();
            if (device != null && usb.hasPermission(device)) connect();
            else status.setText("USB permission declined. Tap Read to retry.");
          }
        }
      };

  @android.annotation.SuppressLint("UnspecifiedRegisterReceiverFlag")
  public void onCreate(Bundle b) {
    super.onCreate(b);
    usb = (UsbManager) getSystemService(USB_SERVICE);
    IntentFilter f = new IntentFilter(action);
    f.addAction(UsbManager.ACTION_USB_DEVICE_DETACHED);
    if (Build.VERSION.SDK_INT >= 33) registerReceiver(receiver, f, RECEIVER_NOT_EXPORTED);
    else registerReceiver(receiver, f);
    ScrollView sc = new ScrollView(this);
    sc.setBackgroundColor(0xfff1f6f7);
    page = box(null, false);
    sc.addView(page);
    page.setPadding(dp(18), dp(26), dp(18), dp(32));
    setContentView(sc);
    text(page, "X2 PRO   /   USB", 14, teal);
    text(page, "Rear buttons", 31, ink);
    text(
        page,
        "Connect directly to the Android device. Close other controller apps. No firmware flash"
            + " needed.",
        15,
        muted);
    LinearLayout b1 = card();
    status = text(b1, "Read both paddles before making changes.", 16, ink);
    status.setTextIsSelectable(true);
    read = button(b1, "Read M1 and M2", true, this::connect);
    for (int i = 0; i < 2; i++) {
      int j = i;
      LinearLayout c = card();
      current[i] = text(c, "", 20, ink);
      LinearLayout row = box(c, true);
      edit[i] = button(row, "Assign", true, () -> choose(j));
      restore[i] = button(row, "Undo last", false, () -> confirm(j, previous[j]));
    }
    LinearLayout c = card();
    text(c, "Live HID test", 20, ink);
    live =
        text(
            c,
            "Press one paddle at a time. Numbers are raw report slots, independent of iOS mapping.",
            15,
            muted);
    monitor =
        button(
            c,
            "Start test",
            false,
            () -> {
              if (testing) stop = true;
              else execute(-2, 0);
            });
    text(page, "", 5, ink);
    render();
  }

  protected void onResume() {
    super.onResume();
    if (read != null) render();
  }

  protected void onStop() {
    stop = true;
    super.onStop();
  }

  protected void onDestroy() {
    stop = true;
    unregisterReceiver(receiver);
    super.onDestroy();
  }

  void connect() {
    if (running || waiting) return;
    state = null;
    render();
    try {
      UsbDevice next = UsbLink.single(usb);
      if (!next.equals(device)) Arrays.fill(previous, -1);
      device = next;
      if (device == null || device.getVendorId() != 0x04b4 || device.getProductId() != 0x2412)
        throw new IOException("Connect one patched X2 Pro.");
      if (!usb.hasPermission(device)) {
        waiting = true;
        status.setText("Allow USB access on the Android device.");
        render();
        usb.requestPermission(
            device,
            PendingIntent.getBroadcast(
                this,
                87,
                new Intent(action).setPackage(getPackageName()),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
      } else execute(-1, 0);
    } catch (Exception e) {
      waiting = false;
      status.setText(e.toString());
      render();
    }
  }

  void choose(int i) {
    new AlertDialog.Builder(this)
        .setTitle("Assign M" + (i + 1))
        .setItems(names, (d, j) -> confirm(i, codes[j] << 8))
        .setNegativeButton("Cancel", null)
        .show();
  }

  void confirm(int i, int v) {
    if (state == null || v < 0) return;
    boolean unknown = !reversible(state[i]);
    if (unknown && v != 0) {
      status.setText("Unknown assignment. Only Clear is available.");
      return;
    }
    String warning = unknown ? "The unknown assignment cannot be restored. " : "";
    new AlertDialog.Builder(this)
        .setTitle("Change M" + (i + 1) + "?")
        .setMessage(
            describe(state[i])
                + "  →  "
                + describe(v)
                + "\n\n"
                + warning
                + "This writes the controller setting."
                + (unknown
                    ? ""
                    : " Undo last stores one previous assignment until you leave this screen or"
                          + " disconnect."))
        .setPositiveButton(
            "Apply",
            (d, k) -> {
              if (state != null) execute(i, v);
            })
        .setNegativeButton("Cancel", null)
        .show();
  }

  byte[] asset(String n) throws IOException {
    byte[] data = new byte[84];
    try (DataInputStream s = new DataInputStream(getAssets().open(n + "-usb.bin"))) {
      s.readFully(data);
    }
    return data;
  }

  int send(UsbLink l, int p, int v) throws Exception {
    byte[] a = packet(p, v);
    byte[] b = l.exchange(a, 1800);

    return decode(b, p, v < 0 ? 0 : 1);
  }

  int[] readBoth(UsbLink l) throws Exception {
    return new int[] {send(l, 1, -1), send(l, 2, -1)};
  }

  void execute(int i, int v) {
    if (running || waiting || device == null) return;
    if (!UpdateService.busy.compareAndSet(false, true)) {
      status.setText("Firmware tools busy. Wait until finished.");
      return;
    }
    UsbDevice target = device;
    int[] before = state;
    running = true;
    testing = i == -2;
    stop = false;
    render();
    status.setText(
        testing
            ? "Listening for gamepad input…"
            : i < 0 ? "Reading assignments…" : "Checking and saving M" + (i + 1) + "…");
    new Thread(
            () -> {
              int[] result = null;
              String msg;
              boolean attempted = false;
              int undo = -1;
              try {
                if (!target.equals(UsbLink.single(usb)) || !usb.hasPermission(target))
                  throw new IOException("Reconnect and read again.");
                try (UsbLink link = new UsbLink(usb, target, asset("official"), asset("patched"))) {
                  if (!link.patched) throw new IOException("Patched X2 required.");
                  link.inspect();
                  if (i == -2) {
                    capture(target);
                    result = before;
                    msg = "Test ended. No changes made.";
                  } else {
                    int[] found = readBoth(link);
                    if (i < 0) {
                      result = found;
                      msg = "Read both assignments. No changes made.";
                    } else if (!Arrays.equals(before, found)) {
                      result = found;
                      msg = "Settings changed. Review them and try again.";
                    } else if (found[i] == v) {
                      result = found;
                      msg = "Already assigned. No changes made.";
                    } else {
                      if (stop) throw new IOException("Screen closed. Read again.");
                      if (!reversible(found[i]) && v != 0)
                        throw new IOException("Unknown assignment. Clear it first.");
                      undo = reversible(found[i]) ? found[i] : -1;
                      attempted = true;
                      send(link, i + 1, v);
                      Thread.sleep(150);
                      result = readBoth(link);
                      msg =
                          result[1 - i] != found[1 - i]
                              ? "Other paddle also changed. Check both."
                              : result[i] == v
                                  ? "M" + (i + 1) + " readback matches. Test the physical button."
                                  : "Readback differs. Check both assignments.";
                    }
                  }
                }
              } catch (Exception e) {
                msg =
                    (attempted ? "Write unverified. Read again before retrying. " : "")
                        + e.toString();
              } finally {
                UpdateService.busy.set(false);
              }
              int saved = undo;
              boolean wrote = attempted;
              int[] done = result;
              String note = msg;
              runOnUiThread(
                  () -> {
                    running = testing = false;
                    if (isDestroyed()) return;
                    if (device == target) {
                      if (wrote) previous[i] = saved;
                      state = done;
                      status.setText(note);
                    }
                    render();
                  });
            })
        .start();
  }

  void capture(UsbDevice d) throws Exception {
    UsbDeviceConnection conn = usb.openDevice(d);
    if (conn == null) throw new IOException("USB unavailable");
    UsbInterface f = d.getInterface(0);
    UsbRequest req = new UsbRequest();
    boolean claimed = false;
    try {
      UsbEndpoint ep = null;
      for (int n = 0; n < f.getEndpointCount(); n++)
        if (f.getEndpoint(n).getAddress() == 129) ep = f.getEndpoint(n);
      if (ep == null
          || f.getId() != 0
          || !(claimed = conn.claimInterface(f, true))
          || !req.initialize(conn, ep)) throw new IOException("Gamepad interface busy");
      ByteBuffer buf = ByteBuffer.allocateDirect(ep.getMaxPacketSize());
      long end = SystemClock.elapsedRealtime() + 30000;
      String prior = "", last = "Waiting for a press";
      runOnUiThread(() -> live.setText("Try A, then M1, then M2."));
      while (!stop && SystemClock.elapsedRealtime() < end) {
        buf.clear();
        if (!req.queue(buf)) throw new IOException("Input unavailable");
        UsbRequest r;
        while (true) {
          try {
            r = conn.requestWait(250);
            break;
          } catch (TimeoutException e) {
            if (stop || SystemClock.elapsedRealtime() >= end) return;
          }
        }
        if (r == null) throw new IOException("Disconnected");
        byte[] data = new byte[buf.position()];
        buf.flip();
        buf.get(data);
        if (data.length < 12 || data[0] != 3) continue;
        String keys = buttons(data);
        if (keys.equals(prior)) continue;
        prior = keys;
        if (!keys.isEmpty()) last = "Slot " + keys;
        String label = keys.isEmpty() ? "Released • last " + last : "Pressed • " + last;
        runOnUiThread(() -> live.setText(label));
      }
    } finally {
      try {
        req.cancel();
        req.close();
      } finally {
        if (claimed) conn.releaseInterface(f);
        conn.close();
      }
    }
  }
}
