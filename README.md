# Ventoy File Manager (VFM)

A simple Android TV file transfer utility with a remote-friendly interface.

## Features in v0.1.0
- Select a source folder and a destination folder using Android's Storage Access Framework.
- Browse the selected source folder.
- Copy or move a selected file to the destination folder.
- Uses Android document providers; it does not format, repartition, or modify Ventoy boot structures.

## Important exFAT limitation
This app does **not** include a kernel-level exFAT driver. It can access an exFAT USB volume only if the TV's Android system exposes that volume through the system file picker (Storage Access Framework). If the TCL firmware cannot mount/expose the exFAT partition, an ordinary third-party app cannot bypass that limitation through this API. The app will not attempt raw USB-disk writes.

## Build
A GitHub Actions workflow builds a debug APK on every push to `main`, and can also be started manually from the Actions tab.

Artifact: `Ventoy-File-Manager-debug`

## Install
Download `app-debug.apk` from the workflow artifact, copy it to the TV, and install it. The app may need to be sideloaded.

## Usage
1. Choose **Selecionar origem** and select the folder on the USB drive.
2. Choose **Selecionar destino** and select the destination folder.
3. Select a file from the list.
4. Choose **Copiar selecionado** or **Mover selecionado**.

The first version transfers files, not folders. Moving means copy first and delete the source only after a successful copy.
