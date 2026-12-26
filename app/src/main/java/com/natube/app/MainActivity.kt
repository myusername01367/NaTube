
package com.natube.app

import android.app.Activity
import android.os.Bundle
import android.os.Environment
import android.webkit.JavascriptInterface
import android.webkit.WebView
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import kotlin.concurrent.thread

class MainActivity : Activity() {

    private lateinit var web: WebView

    private var status = "ready"
    private var message = "Ready"
    private var progress = 0

    private val downloadDir: File =
        Environment.getExternalStoragePublicDirectory(
            Environment.DIRECTORY_DOWNLOADS
        )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        web = WebView(this)
        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        web.settings.allowFileAccess = true

        web.addJavascriptInterface(Bridge(), "Android")

        setContentView(web)

        web.loadDataWithBaseURL(
            null,
            HTML,
            "text/html",
            "UTF-8",
            null
        )

        thread {
            try {
                YoutubeDL.getInstance().init(this)
                YoutubeDL.getInstance().updateYoutubeDL(this)
            } catch (e: Exception) {
                message = "Engine error: ${e.message}"
            }
        }
    }

    inner class Bridge {

        @JavascriptInterface
        fun getStatus(): String {
            return JSONObject()
                .put("status", status)
                .put("message", message)
                .put("progress", progress)
                .toString()
        }

        @JavascriptInterface
        fun download(url: String, mode: String) {

            if (status == "downloading") return

            status = "downloading"
            progress = 0
            message = "Starting download..."

            thread {
                try {

                    if (!downloadDir.exists()) {
                        downloadDir.mkdirs()
                    }

                    val outName = "%(title)s.%(ext)s"

                    val request = YoutubeDLRequest(url)

                    request.addOption(
                        "-o",
                        File(downloadDir, outName).absolutePath
                    )

                    if (mode == "audio") {

                        request.addOption("-x")
                        request.addOption("--audio-format", "mp3")

                    } else {

                        request.addOption("-f", "best")
                        request.addOption(
                            "--merge-output-format",
                            "mp4"
                        )
                    }

                    YoutubeDL.getInstance().execute(
                        request,
                        "natube"
                    ) { p, _, _ ->

                        progress = p.toInt().coerceIn(0, 100)
                        message = "Downloading... $progress%"
                    }

                    status = "done"
                    progress = 100
                    message = "Done! Saved in Download folder"

                } catch (e: Exception) {

                    if (status != "cancelled") {
                        status = "failed"
                        message = "Failed: ${e.message}"
                    }
                }
            }
        }

        @JavascriptInterface
        fun cancel() {

            status = "cancelled"
            message = "Download cancelled"

            YoutubeDL.getInstance()
                .destroyProcessById("natube")
        }

        @JavascriptInterface
        fun clear() {

            if (status != "downloading") {
                status = "ready"
                message = "Ready"
                progress = 0
            }
        }

        @JavascriptInterface
        fun listFiles(kind: String): String {

            val exts = if (kind == "video") {
                setOf("mp4", "m4v", "mov", "webm", "mkv")
            } else {
                setOf("mp3", "m4a", "aac", "wav", "ogg", "opus")
            }

            val arr = JSONArray()

            downloadDir.listFiles()
                ?.filter {
                    it.isFile &&
                    it.extension.lowercase() in exts
                }
                ?.sortedByDescending {
                    it.lastModified()
                }
                ?.forEach {

                    arr.put(
                        JSONObject()
                            .put("name", it.name)
                            .put("url", "file://" + it.absolutePath)
                    )
                }

            return JSONObject()
                .put("files", arr)
                .toString()
        }

        @JavascriptInterface
        fun deleteFile(name: String): Boolean {

            return File(
                downloadDir,
                File(name).name
            ).delete()
        }
    }

    companion object {

        val HTML = """
<!DOCTYPE html>
<html>
<head>

<meta name="viewport" content="width=device-width, initial-scale=1">
<meta charset="utf-8">

<title>NaTube</title>

<style>

:root {
    color-scheme: dark;
}

* {
    box-sizing: border-box;
}

body {
    background: #0B0714;
    color: #fff;
    font-family: system-ui, sans-serif;
    max-width: 520px;
    margin: auto;
    padding: 16px;
    padding-bottom: 92px;
}

.card {
    background: #17102A;
    border: 1px solid #2A1F4D;
    border-radius: 16px;
    padding: 16px;
    margin-bottom: 12px;
}

input, select {
    width: 100%;
    background: #0B0714;
    border: 1px solid #2A1F4D;
    color: #fff;
    padding: 12px;
    border-radius: 12px;
    margin: 8px 0;
}

button {
    background: #8B5CF6;
    border: 0;
    color: #fff;
    padding: 13px;
    border-radius: 12px;
    width: 100%;
    font-size: 15px;
    margin-top: 8px;
}

button.secondary {
    background: #1E1540;
    border: 1px solid #2A1F4D;
}

button:disabled {
    opacity: .45;
}

.controls {
    display: grid;
    grid-template-columns: 1fr 1fr;
    gap: 8px;
}

.progress-track {
    height: 12px;
    background: #0B0714;
    border: 1px solid #2A1F4D;
    border-radius: 99px;
    overflow: hidden;
    margin: 12px 0 6px;
}

.progress-fill {
    height: 100%;
    width: 0;
    background: #8B5CF6;
    transition: width .25s;
}

.muted {
    color: #A99BC7;
    font-size: 13px;
}

.tab-view {
    display: none;
}

.tab-view.active {
    display: block;
}

.bottom-tabs {
    position: fixed;
    bottom: 0;
    left: 50%;
    transform: translateX(-50%);
    width: min(100%, 520px);
    display: grid;
    grid-template-columns: repeat(3, 1fr);
    gap: 8px;
    padding: 10px 16px;
    background: #0B0714;
    border-top: 1px solid #2A1F4D;
}

.bottom-tabs button {
    margin: 0;
    background: transparent;
    color: #A99BC7;
    font-size: 13px;
}

.bottom-tabs button.active {
    color: #fff;
    background: #1E1540;
}

.media-list {
    list-style: none;
    padding: 0;
}

.media-list li {
    display: flex;
    gap: 8px;
    margin-top: 8px;
}

.media-list li > button:first-child {
    flex: 1;
    text-align: left;
    overflow-wrap: anywhere;
}

.delete-button {
    width: auto;
    background: #7f1d1d;
}

video, audio {
    width: 100%;
    margin-top: 12px;
    border-radius: 12px;
}

</style>
</head>

<body>

<section id="homeView" class="tab-view active">

<h2>NaTube</h2>

<div class="card">

<input
    id="url"
    type="url"
    placeholder="Paste YouTube Link Here..."
>

<select id="mode">

<option value="video">
VIDEO - MP4
</option>

<option value="audio">
AUDIO - MP3
</option>

</select>

<button id="downloadButton">
DOWNLOAD
</button>

<div class="progress-track">
    <div id="progressFill" class="progress-fill"></div>
</div>

<p id="progressText" class="muted">0%</p>

<div class="controls">

<button
    id="cancelButton"
    class="secondary"
    disabled
>
CANCEL
</button>

<button
    id="clearButton"
    class="secondary"
>
CLEAR
</button>

</div>

</div>

<div class="card">

<b>Status:</b>

<p id="message">Ready</p>

<p class="muted">
Files are saved in File Manager &gt; Download.
</p>

</div>

</section>

<section id="videoView" class="tab-view">

<h2>PlayV</h2>

<div class="card">

<p class="muted" id="videoNote"></p>

<ul class="media-list" id="videoList"></ul>

<video
    id="videoPlayer"
    controls
    playsinline
    hidden
></video>

</div>

</section>

<section id="audioView" class="tab-view">

<h2>PlayA</h2>

<div class="card">

<p class="muted" id="audioNote"></p>

<ul class="media-list" id="audioList"></ul>

<audio
    id="audioPlayer"
    controls
    hidden
></audio>

</div>

</section>

<nav class="bottom-tabs">

<button class="active" data-view="homeView">
Home
</button>

<button data-view="videoView">
PlayV
</button>

<button data-view="audioView">
PlayA
</button>

</nav>

<script>

const ${'$'} = id => document.getElementById(id);

document.querySelectorAll('.bottom-tabs button')
.forEach(b => {

    b.addEventListener('click', () => {

        document.querySelectorAll('.tab-view')
        .forEach(v => {

            v.classList.toggle(
                'active',
                v.id === b.dataset.view
            );

        });

        document.querySelectorAll('.bottom-tabs button')
        .forEach(x => {

            x.classList.toggle('active', x === b);

        });

        if (b.dataset.view === 'videoView') {
            loadMedia('video');
        }

        if (b.dataset.view === 'audioView') {
            loadMedia('audio');
        }

    });

});

${'$'}('downloadButton').addEventListener('click', () => {

    const url = ${'$'}('url').value.trim();

    if (!url) {

        ${'$'}('message').textContent =
            'Paste a video link first.';

        return;
    }

    Android.download(
        url,
        ${'$'}('mode').value
    );

    ${'$'}('url').value = '';

});

${'$'}('cancelButton').addEventListener('click', () => {

    Android.cancel();

});

${'$'}('clearButton').addEventListener('click', () => {

    Android.clear();

});

function loadMedia(kind) {

    const data = JSON.parse(
        Android.listFiles(kind)
    );

    const list = ${'$'}(kind + 'List');

    const note = ${'$'}(kind + 'Note');

    const player = ${'$'}(kind + 'Player');

    list.replaceChildren();

    note.textContent = data.files.length
        ? 'Tap a file to play it.'
        : 'No downloaded ' + kind + ' files found.';

    data.files.forEach(file => {

        const li = document.createElement('li');

        const btn = document.createElement('button');

        btn.className = 'secondary';

        btn.textContent = file.name;

        btn.addEventListener('click', () => {

            player.src = file.url;

            player.hidden = false;

            player.play();

        });

        const del = document.createElement('button');

        del.className = 'delete-button';

        del.textContent = 'DELETE';

        del.addEventListener('click', () => {

            if (confirm('Delete "' + file.name + '"?')) {

                Android.deleteFile(file.name);

                loadMedia(kind);

            }

        });

        li.appendChild(btn);

        li.appendChild(del);

        list.appendChild(li);

    });

}

function refresh() {

    const data = JSON.parse(
        Android.getStatus()
    );

    ${'$'}('message').textContent = data.message;

    ${'$'}('progressFill').style.width =
        data.progress + '%';

    ${'$'}('progressText').textContent =
        data.progress + '%';

    const busy = data.status === 'downloading';

    ${'$'}('downloadButton').disabled = busy;

    ${'$'}('cancelButton').disabled = !busy;

}

refresh();

setInterval(refresh, 1000);

</script>

</body>
</html>
"""
    }
}
