package com.example.util

object DiagnosticHtml {
  fun buildHtml(): String =
    """
    <!DOCTYPE html>
    <html lang="id">
    <head>
      <meta charset="utf-8" />
      <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0" />
      <title>Uji Kamera &amp; GPS WebView</title>
      <style>
        :root {
          --bg: #f5f7fa;
          --card: #ffffff;
          --text: #0f172a;
          --muted: #475569;
          --border: #e2e8f0;
          --teal: #0b6e69;
          --teal-soft: #ccf0ec;
          --indigo: #2563eb;
          --danger: #dc2626;
          --ok: #059669;
        }
        * { box-sizing: border-box; font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif; }
        body {
          margin: 0;
          padding: 16px;
          background: var(--bg);
          color: var(--text);
          line-height: 1.5;
        }
        .header {
          background: linear-gradient(135deg, #0b6e69, #0f4c47);
          color: #fff;
          padding: 18px;
          border-radius: 18px;
          margin-bottom: 14px;
        }
        .header h1 { margin: 0 0 6px; font-size: 20px; }
        .header p { margin: 0; font-size: 13px; opacity: 0.9; }
        .card {
          background: var(--card);
          border: 1px solid var(--border);
          border-radius: 16px;
          padding: 16px;
          margin-bottom: 14px;
        }
        .card h2 { margin: 0 0 6px; font-size: 16px; display: flex; align-items: center; justify-content: space-between; }
        .badge {
          font-size: 11px;
          padding: 3px 9px;
          border-radius: 99px;
          background: #e2e8f0;
          color: #334155;
          font-weight: 600;
        }
        .badge.ok { background: #d1fae5; color: #065f46; }
        .badge.err { background: #fee2e2; color: #991b1b; }
        p.desc { margin: 0 0 12px; font-size: 13px; color: var(--muted); }
        button, label.file-btn {
          display: inline-flex;
          align-items: center;
          justify-content: center;
          min-height: 44px;
          padding: 10px 16px;
          border: none;
          border-radius: 12px;
          font-size: 14px;
          font-weight: 600;
          cursor: pointer;
          margin-right: 8px;
          margin-top: 6px;
        }
        .btn-teal { background: var(--teal); color: #fff; }
        .btn-indigo { background: var(--indigo); color: #fff; }
        .btn-outline { background: #f1f5f9; color: var(--text); border: 1px solid var(--border); }
        .result {
          margin-top: 12px;
          padding: 12px;
          border-radius: 12px;
          background: #f8fafc;
          border: 1px solid var(--border);
          font-size: 13px;
          word-break: break-word;
        }
        video, img.preview {
          width: 100%;
          max-height: 260px;
          object-fit: cover;
          border-radius: 12px;
          margin-top: 12px;
          background: #0f172a;
          display: none;
        }
        input[type="file"] { display: none; }
      </style>
    </head>
    <body>
      <div class="header">
        <h1>Halaman Uji WebView Langsung</h1>
        <p>Gunakan halaman ini untuk menguji API browser asli (GPS, Kamera WebRTC, dan Upload Foto) melalui izin Android di aplikasi ini.</p>
      </div>

      <div class="card">
        <h2>
          <span>1. Uji Lokasi GPS</span>
          <span id="gps-badge" class="badge">Siap</span>
        </h2>
        <p class="desc">Memanggil <code>navigator.geolocation.getCurrentPosition()</code> langsung ke sensor lokasi perangkat.</p>
        <button class="btn-teal" onclick="testGps()">Ambil Koordinat GPS</button>
        <div id="gps-result" class="result">Belum diuji. Ketuk tombol di atas.</div>
      </div>

      <div class="card">
        <h2>
          <span>2. Uji Kamera Live (WebRTC)</span>
          <span id="cam-badge" class="badge">Siap</span>
        </h2>
        <p class="desc">Memanggil <code>navigator.mediaDevices.getUserMedia({ video: true })</code> seperti aplikasi absensi atau QR scanner.</p>
        <button class="btn-indigo" onclick="startCamera('environment')">Kamera Belakang</button>
        <button class="btn-outline" onclick="startCamera('user')">Kamera Depan</button>
        <button class="btn-outline" onclick="stopCamera()">Hentikan</button>
        <video id="video" autoplay playsinline muted></video>
        <div id="cam-result" class="result">Belum diuji. Ketuk salah satu tombol kamera.</div>
      </div>

      <div class="card">
        <h2>
          <span>3. Uji Upload Foto (File Input)</span>
          <span id="file-badge" class="badge">Siap</span>
        </h2>
        <p class="desc">Menguji elemen <code>&lt;input type="file" accept="image/*" capture="environment"&gt;</code> untuk formulir web.</p>
        <label class="file-btn btn-teal">
          Pilih / Ambil Foto
          <input id="photo-input" type="file" accept="image/*" capture="environment" onchange="onPhotoPicked(event)" />
        </label>
        <img id="photo-preview" class="preview" alt="Pratinjau foto" />
        <div id="file-result" class="result">Belum ada file dipilih.</div>
      </div>

      <script>
        let activeStream = null;

        function setStatus(id, text, cls) {
          const el = document.getElementById(id);
          el.textContent = text;
          el.className = 'badge ' + (cls || '');
        }

        function testGps() {
          const out = document.getElementById('gps-result');
          if (!navigator.geolocation) {
            setStatus('gps-badge', 'Tidak didukung', 'err');
            out.textContent = 'Geolocation API tidak tersedia di WebView ini.';
            return;
          }
          setStatus('gps-badge', 'Meminta...', '');
          out.textContent = 'Menunggu izin dan sinyal GPS perangkat...';
          navigator.geolocation.getCurrentPosition(
            function (pos) {
              setStatus('gps-badge', 'Berhasil', 'ok');
              const lat = pos.coords.latitude.toFixed(6);
              const lng = pos.coords.longitude.toFixed(6);
              const acc = Math.round(pos.coords.accuracy);
              out.textContent = 'Latitude: ' + lat + ' | Longitude: ' + lng + ' | Akurasi: ±' + acc + ' meter';
            },
            function (err) {
              setStatus('gps-badge', 'Gagal', 'err');
              out.textContent = 'Gagal membaca lokasi (' + err.code + '): ' + err.message;
            },
            { enableHighAccuracy: true, timeout: 15000, maximumAge: 0 }
          );
        }

        async function startCamera(facing) {
          const out = document.getElementById('cam-result');
          const video = document.getElementById('video');
          stopCamera();
          if (!navigator.mediaDevices || !navigator.mediaDevices.getUserMedia) {
            setStatus('cam-badge', 'Tidak didukung', 'err');
            out.textContent = 'getUserMedia membutuhkan konteks HTTPS dan dukungan kamera WebRTC.';
            return;
          }
          setStatus('cam-badge', 'Meminta...', '');
          out.textContent = 'Meminta izin kamera perangkat...';
          try {
            const stream = await navigator.mediaDevices.getUserMedia({
              video: { facingMode: facing },
              audio: false
            });
            activeStream = stream;
            video.srcObject = stream;
            video.style.display = 'block';
            setStatus('cam-badge', 'Aktif', 'ok');
            out.textContent = 'Kamera aktif (' + (facing === 'user' ? 'Depan' : 'Belakang') + ').';
          } catch (err) {
            setStatus('cam-badge', 'Ditolak', 'err');
            out.textContent = 'Gagal mengakses kamera: ' + err.name + ' - ' + err.message;
          }
        }

        function stopCamera() {
          const video = document.getElementById('video');
          if (activeStream) {
            activeStream.getTracks().forEach(t => t.stop());
            activeStream = null;
          }
          video.srcObject = null;
          video.style.display = 'none';
          setStatus('cam-badge', 'Siap', '');
        }

        function onPhotoPicked(event) {
          const file = event.target.files && event.target.files[0];
          const out = document.getElementById('file-result');
          const img = document.getElementById('photo-preview');
          if (!file) {
            setStatus('file-badge', 'Batal', '');
            out.textContent = 'Pemilihan foto dibatalkan.';
            return;
          }
          setStatus('file-badge', 'Berhasil', 'ok');
          const sizeKb = Math.max(1, Math.round(file.size / 1024));
          out.textContent = 'File: ' + file.name + ' (' + sizeKb + ' KB)';
          const reader = new FileReader();
          reader.onload = function (e) {
            img.src = e.target.result;
            img.style.display = 'block';
          };
          reader.readAsDataURL(file);
        }
      </script>
    </body>
    </html>
    """.trimIndent()
}
