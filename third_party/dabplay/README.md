# Code from DABplay+

The USB drivers, DAB decoder, radio engine and audio output here come from
https://github.com/jvspier/dabplayplus (commit 8eff78f84025012d14d8fa388e0f819f1fcee1d7), MIT
licence (see LICENSE). Its UI, logo downloading and branding are not included.

Copied unchanged, apart from two things: a queued Pause also ends a band scan
(engine/DabEngine.kt), and the output has a volume of its own with a boost
(audio/AudioPlayer.kt, audio/Boost.kt).
