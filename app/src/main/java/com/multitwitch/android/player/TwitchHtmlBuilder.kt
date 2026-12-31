package com.multitwitch.android.player

import com.multitwitch.android.model.StreamPlatform

object TwitchHtmlBuilder {
    const val PARENT_DOMAIN = "multitwitch.app"
    const val BASE_URL = "https://$PARENT_DOMAIN/"
    const val LOGIN_URL = "https://www.twitch.tv/login"
    const val YOUTUBE_BROWSE_URL = "https://m.youtube.com"

    fun buildPlayerHtml(platform: StreamPlatform, sourceId: String, initiallyMuted: Boolean): String {
        return when (platform) {
            StreamPlatform.TWITCH -> buildTwitchPlayerHtml(sourceId, initiallyMuted)
            StreamPlatform.YOUTUBE -> buildYouTubePlayerHtml(sourceId, initiallyMuted)
        }
    }

    fun buildChatUrl(platform: StreamPlatform, sourceId: String): String {
        return when (platform) {
            StreamPlatform.TWITCH -> {
                val safeChannel = sourceId.replace(Regex("[^a-zA-Z0-9_]"), "")
                "https://www.twitch.tv/popout/$safeChannel/chat?darkpopout"
            }
            StreamPlatform.YOUTUBE -> {
                val safeId = sourceId.replace(Regex("[^a-zA-Z0-9_-]"), "")
                "https://www.youtube.com/live_chat?is_popout=1&v=$safeId&dark_theme=1"
            }
        }
    }

    fun buildTwitchPlayerHtml(channel: String, initiallyMuted: Boolean): String {
        val safeChannel = channel.replace(Regex("[^a-zA-Z0-9_]"), "")
        // Use a 640px CSS viewport width so a 16:9 tile always reports >= 640x360 CSS px,
        // satisfying Twitch's 400x300 minimum embed size requirement for autoplay on phones.
        return """
            <!DOCTYPE html>
            <html>
            <head>
              <meta charset="utf-8" />
              <meta name="viewport" content="width=640, user-scalable=no" />
              <style>
                * { box-sizing: border-box; margin: 0; padding: 0; }
                html, body {
                  width: 100%;
                  height: 100%;
                  overflow: hidden;
                  background-color: #0E0E10;
                }
                #twitch-player {
                  position: fixed;
                  inset: 0;
                  width: 100%;
                  height: 100%;
                  background-color: #0E0E10;
                }
                #twitch-player iframe {
                  width: 100% !important;
                  height: 100% !important;
                  border: 0;
                  display: block;
                }
              </style>
              <script src="https://player.twitch.tv/js/embed/v1.js"></script>
            </head>
            <body>
              <div id="twitch-player"></div>
              <script>
                (function() {
                  var isReady = false;
                  var desiredMuted = ${if (initiallyMuted) "true" else "false"};
                  var desiredQualityMode = 'auto';
                  var lastAppliedQualityGroup = null;
                  var intentionallyPaused = false;
                  var autoResumeCount = 0;
                  var lastAutoResumeAt = 0;
                  var player = null;

                  function notify(fnName, arg) {
                    try {
                      if (window.AndroidBridge && typeof window.AndroidBridge[fnName] === 'function') {
                        if (arg === undefined) {
                          window.AndroidBridge[fnName]();
                        } else {
                          window.AndroidBridge[fnName](arg);
                        }
                      }
                    } catch (e) {}
                  }

                  function applyMute(muted) {
                    desiredMuted = !!muted;
                    if (!player || !isReady) return;
                    try {
                      player.setMuted(desiredMuted);
                      if (!desiredMuted) {
                        var vol = player.getVolume();
                        if (typeof vol === 'number' && vol < 0.05) {
                          player.setVolume(1.0);
                        }
                      }
                    } catch (e) {}
                  }

                  function parseQualityMeta(q) {
                    var label = String((q && (q.name || q.group)) || '');
                    var h = (q && typeof q.height === 'number' && q.height > 0) ? q.height : 0;
                    if (!h) {
                      var hm = label.match(/(\d{3,4})p/i);
                      if (hm) h = parseInt(hm[1], 10);
                    }
                    var fps = (q && typeof q.framerate === 'number' && q.framerate > 0) ? q.framerate : 0;
                    if (!fps) {
                      var fm = label.match(/p(\d{2})/i);
                      fps = fm ? parseInt(fm[1], 10) : 30;
                    }
                    return { group: q.group, height: h, fps: fps };
                  }

                  function applyQualityMode(mode) {
                    desiredQualityMode = mode || 'auto';
                    if (!player || !isReady) return;
                    try {
                      if (desiredQualityMode === 'auto') {
                        if (lastAppliedQualityGroup !== 'auto') {
                          player.setQuality('auto');
                          lastAppliedQualityGroup = 'auto';
                        }
                        return;
                      }
                      var list = (typeof player.getQualities === 'function') ? player.getQualities() : null;
                      if (!list || !list.length) return;
                      var candidates = [];
                      for (var i = 0; i < list.length; i++) {
                        var q = list[i];
                        if (!q || !q.group || q.group === 'auto') continue;
                        var meta = parseQualityMeta(q);
                        if (meta.height > 0) candidates.push(meta);
                      }
                      if (!candidates.length) return;

                      var maxH = (desiredQualityMode === 'grid_secondary') ? 480 : 720;
                      var maxFps = (desiredQualityMode === 'grid_secondary') ? 35 : 65;

                      var best = null;
                      for (var j = 0; j < candidates.length; j++) {
                        var c = candidates[j];
                        if (c.height <= maxH && c.fps <= maxFps) {
                          if (!best || c.height > best.height || (c.height === best.height && c.fps > best.fps)) {
                            best = c;
                          }
                        }
                      }
                      if (!best) {
                        for (var k = 0; k < candidates.length; k++) {
                          var c2 = candidates[k];
                          if (c2.height <= maxH && (!best || c2.height > best.height)) {
                            best = c2;
                          }
                        }
                      }
                      if (!best) {
                        candidates.sort(function(a, b) { return a.height - b.height; });
                        best = candidates[0];
                      }

                      if (best && best.group) {
                        var current = (typeof player.getQuality === 'function') ? player.getQuality() : lastAppliedQualityGroup;
                        if (current !== best.group) {
                          player.setQuality(best.group);
                        }
                        lastAppliedQualityGroup = best.group;
                      }
                    } catch (e) {}
                  }

                  window.mtSetQualityMode = function(mode) {
                    applyQualityMode(mode);
                  };

                  window.mtSetMuted = function(muted) {
                    applyMute(muted);
                  };

                  window.mtPlay = function() {
                    intentionallyPaused = false;
                    if (player && isReady) {
                      try { player.play(); } catch (e) {}
                    }
                  };

                  window.mtEnsurePlaying = function(muted) {
                    intentionallyPaused = false;
                    applyMute(muted);
                    if (!player || !isReady) return;
                    try {
                      player.play();
                    } catch (e) {}

                    setTimeout(function() {
                      if (!player || !isReady || intentionallyPaused) return;
                      try {
                        if (typeof player.isPaused === 'function' && player.isPaused()) {
                          player.setMuted(true);
                          player.play();
                          setTimeout(function() {
                            applyMute(desiredMuted);
                          }, 250);
                        }
                      } catch (e) {}
                    }, 350);

                    setTimeout(function() {
                      if (!player || !isReady || intentionallyPaused) return;
                      try {
                        if (typeof player.isPaused === 'function' && player.isPaused()) {
                          player.play();
                          applyMute(desiredMuted);
                        }
                      } catch (e) {}
                    }, 1000);
                  };

                  window.mtPause = function() {
                    intentionallyPaused = true;
                    if (player && isReady) {
                      try { player.pause(); } catch (e) {}
                    }
                  };

                  function initPlayer() {
                    if (typeof Twitch === 'undefined' || !Twitch.Player) {
                      setTimeout(initPlayer, 250);
                      return;
                    }
                    player = new Twitch.Player("twitch-player", {
                      width: "100%",
                      height: "100%",
                      channel: "$safeChannel",
                      parent: ["$PARENT_DOMAIN"],
                      autoplay: true,
                      muted: desiredMuted
                    });

                    player.addEventListener(Twitch.Player.READY, function() {
                      isReady = true;
                      applyMute(desiredMuted);
                      applyQualityMode(desiredQualityMode);
                      try { player.play(); } catch (e) {}
                      notify('onReady');
                    });

                    player.addEventListener(Twitch.Player.PLAYING, function() {
                      autoResumeCount = 0;
                      applyQualityMode(desiredQualityMode);
                      setTimeout(function() {
                        applyQualityMode(desiredQualityMode);
                      }, 1500);
                    });

                    player.addEventListener(Twitch.Player.PAUSE, function() {
                      // Android Chromium pauses muted sibling WebViews when another WebView
                      // unmutes and acquires Android Audio Focus. Auto-resume muted tiles.
                      if (intentionallyPaused || !desiredMuted || !isReady) return;
                      var now = Date.now();
                      if (now - lastAutoResumeAt > 5000) {
                        autoResumeCount = 0;
                      }
                      if (autoResumeCount >= 4) return;
                      autoResumeCount++;
                      lastAutoResumeAt = now;
                      setTimeout(function() {
                        if (intentionallyPaused || !desiredMuted || !player || !isReady) return;
                        try {
                          player.setMuted(true);
                          player.play();
                        } catch (e) {}
                      }, 180);
                    });

                    player.addEventListener(Twitch.Player.ONLINE, function() {
                      notify('onOfflineChanged', false);
                    });

                    player.addEventListener(Twitch.Player.OFFLINE, function() {
                      notify('onOfflineChanged', true);
                    });
                  }

                  initPlayer();
                })();
              </script>
            </body>
            </html>
        """.trimIndent()
    }

    fun buildYouTubePlayerHtml(videoId: String, initiallyMuted: Boolean): String {
        val safeId = videoId.replace(Regex("[^a-zA-Z0-9_-]"), "")
        val origin = "https://$PARENT_DOMAIN"
        return """
            <!DOCTYPE html>
            <html>
            <head>
              <meta charset="utf-8" />
              <meta name="referrer" content="strict-origin-when-cross-origin" />
              <meta name="viewport" content="width=1280, user-scalable=no" />
              <style>
                * { box-sizing: border-box; margin: 0; padding: 0; }
                html, body {
                  width: 100%;
                  height: 100%;
                  overflow: hidden;
                  background-color: #0E0E10;
                }
                #yt-player, #yt-player iframe {
                  position: fixed;
                  inset: 0;
                  width: 100% !important;
                  height: 100% !important;
                  border: 0;
                  display: block;
                  background-color: #0E0E10;
                }
              </style>
            </head>
            <body>
              <div id="yt-player"></div>
              <script>
                (function() {
                  var isReady = false;
                  var desiredMuted = ${if (initiallyMuted) "true" else "false"};
                  var desiredQualityMode = 'auto';
                  var intentionallyPaused = false;
                  var autoResumeCount = 0;
                  var lastAutoResumeAt = 0;
                  var player = null;

                  function notify(fnName, arg) {
                    try {
                      if (window.AndroidBridge && typeof window.AndroidBridge[fnName] === 'function') {
                        if (arg === undefined) {
                          window.AndroidBridge[fnName]();
                        } else {
                          window.AndroidBridge[fnName](arg);
                        }
                      }
                    } catch (e) {}
                  }

                  function reportTitle() {
                    try {
                      if (player && typeof player.getVideoData === 'function') {
                        var data = player.getVideoData();
                        if (data && data.title) {
                          notify('onTitleChanged', data.title);
                        }
                      }
                    } catch (e) {}
                  }

                  function applyMute(muted) {
                    desiredMuted = !!muted;
                    if (!player || !isReady) return;
                    try {
                      if (desiredMuted) {
                        player.mute();
                      } else {
                        player.unMute();
                        if (typeof player.getVolume === 'function' && player.getVolume() < 5) {
                          player.setVolume(100);
                        }
                      }
                    } catch (e) {}
                  }

                  function applyQualityMode(mode) {
                    desiredQualityMode = mode || 'auto';
                    if (!player || !isReady) return;
                    try {
                      var target = 'hd720';
                      var minQ = 'hd720';
                      var maxQ = 'hd1080';
                      if (desiredQualityMode === 'grid_secondary') {
                        target = 'large';
                        minQ = 'medium';
                        maxQ = 'large';
                      } else if (desiredQualityMode === 'grid_primary') {
                        target = 'hd720';
                        minQ = 'large';
                        maxQ = 'hd720';
                      }
                      if (typeof player.setPlaybackQualityRange === 'function') {
                        player.setPlaybackQualityRange(minQ, maxQ);
                      }
                      if (typeof player.setPlaybackQuality === 'function') {
                        player.setPlaybackQuality(target);
                      }
                    } catch (e) {}
                  }

                  window.mtSetQualityMode = function(mode) {
                    applyQualityMode(mode);
                  };

                  window.mtSetMuted = function(muted) {
                    applyMute(muted);
                  };

                  window.mtPlay = function() {
                    intentionallyPaused = false;
                    if (player && isReady) {
                      try { player.playVideo(); } catch (e) {}
                    }
                  };

                  window.mtEnsurePlaying = function(muted) {
                    intentionallyPaused = false;
                    applyMute(muted);
                    if (!player || !isReady) return;
                    try { player.playVideo(); } catch (e) {}

                    setTimeout(function() {
                      if (!player || !isReady || intentionallyPaused) return;
                      try {
                        var st = player.getPlayerState();
                        // 1 = PLAYING, 3 = BUFFERING
                        if (st !== 1 && st !== 3) {
                          player.mute();
                          player.playVideo();
                          setTimeout(function() {
                            applyMute(desiredMuted);
                          }, 250);
                        }
                      } catch (e) {}
                    }, 350);

                    setTimeout(function() {
                      if (!player || !isReady || intentionallyPaused) return;
                      try {
                        var st = player.getPlayerState();
                        if (st !== 1 && st !== 3) {
                          player.playVideo();
                          applyMute(desiredMuted);
                        }
                      } catch (e) {}
                    }, 1000);
                  };

                  window.mtPause = function() {
                    intentionallyPaused = true;
                    if (player && isReady) {
                      try { player.pauseVideo(); } catch (e) {}
                    }
                  };

                  window.onYouTubeIframeAPIReady = function() {
                    player = new YT.Player('yt-player', {
                      width: '100%',
                      height: '100%',
                      videoId: '$safeId',
                      playerVars: {
                        autoplay: 1,
                        mute: desiredMuted ? 1 : 0,
                        playsinline: 1,
                        enablejsapi: 1,
                        rel: 0,
                        modestbranding: 1,
                        cc_load_policy: 0,
                        vq: 'hd720',
                        origin: '$origin'
                      },
                      events: {
                        onReady: function(event) {
                          isReady = true;
                          try {
                            var iframe = event.target.getIframe();
                            if (iframe) {
                              iframe.setAttribute('referrerpolicy', 'strict-origin-when-cross-origin');
                            }
                            if (typeof event.target.setPlaybackQuality === 'function') {
                              event.target.setPlaybackQuality('hd720');
                            }
                          } catch (e) {}
                          applyMute(desiredMuted);
                          applyQualityMode(desiredQualityMode);
                          try { event.target.playVideo(); } catch (e) {}
                          reportTitle();
                          notify('onReady');
                        },
                        onStateChange: function(event) {
                          if (event.data === 1) {
                            autoResumeCount = 0;
                            applyQualityMode(desiredQualityMode);
                            reportTitle();
                            notify('onOfflineChanged', false);
                          } else if (event.data === 2) {
                            // Auto-resume muted sibling tiles if Chromium paused them on audio-focus switch
                            if (intentionallyPaused || !desiredMuted || !isReady) return;
                            var now = Date.now();
                            if (now - lastAutoResumeAt > 5000) {
                              autoResumeCount = 0;
                            }
                            if (autoResumeCount >= 4) return;
                            autoResumeCount++;
                            lastAutoResumeAt = now;
                            setTimeout(function() {
                              if (intentionallyPaused || !desiredMuted || !player || !isReady) return;
                              try {
                                player.mute();
                                player.playVideo();
                              } catch (e) {}
                            }, 180);
                          }
                        },
                        onError: function(event) {
                          // 101 / 150 = embed disabled by owner; 100 = not found
                          notify('onOfflineChanged', true);
                        }
                      }
                    });
                  };

                  var tag = document.createElement('script');
                  tag.src = 'https://www.youtube.com/iframe_api';
                  var firstScript = document.getElementsByTagName('script')[0];
                  firstScript.parentNode.insertBefore(tag, firstScript);
                })();
              </script>
            </body>
            </html>
        """.trimIndent()
    }
}
