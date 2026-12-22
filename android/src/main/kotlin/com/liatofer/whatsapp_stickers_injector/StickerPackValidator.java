/*
 * Copyright (c) WhatsApp Inc. and its affiliates.
 * All rights reserved.
 *
 * This source code is licensed under the BSD-style license found in the
 * LICENSE file in the root directory of this source tree.
 */

package com.liatofer.whatsapp_stickers_injector;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.text.TextUtils;
import android.util.Log;
import android.util.Patterns;
import android.webkit.URLUtil;

import androidx.annotation.NonNull;

import java.io.File;
import java.io.IOException;
import java.net.MalformedURLException;
import java.net.URL;
import java.util.List;

class StickerPackValidator {
    private static final int STICKER_FILE_SIZE_LIMIT_KB = 100;
    // WhatsApp's animated sticker rules: at most 500 KB (a real KiB, unlike ONE_KIBIBYTE below),
    // every frame at least 8 ms, the whole loop at most 10 s, and exactly 512x512.
    private static final long ANIMATED_STICKER_FILE_SIZE_LIMIT_BYTES = 500 * 1024;
    private static final int ANIMATED_FRAME_DURATION_MIN_MS = 8;
    private static final long ANIMATED_TOTAL_DURATION_MAX_MS = 10_000;
    static final int EMOJI_MAX_LIMIT = 3;
    private static final int EMOJI_MIN_LIMIT = 1;
    private static final int IMAGE_HEIGHT = 512;
    private static final int IMAGE_WIDTH = 512;
    private static final int STICKER_SIZE_MIN = 3;
    private static final int STICKER_SIZE_MAX = 30;
    private static final int CHAR_COUNT_MAX = 128;
    private static final long ONE_KIBIBYTE = 8 * 1024;
    private static final int TRAY_IMAGE_FILE_SIZE_MAX_KB = 50;
    private static final int TRAY_IMAGE_DIMENSION_MIN = 24;
    private static final int TRAY_IMAGE_DIMENSION_MAX = 512;
    private static final String PLAY_STORE_DOMAIN = "play.google.com";
    private static final String APPLE_STORE_DOMAIN = "apps.apple.com";
    private static final String LEGACY_APPLE_STORE_DOMAIN = "itunes.apple.com";

    /**
     * Checks whether a sticker pack contains valid data
     */
    static void verifyStickerPackValidity(@NonNull Context context, @NonNull StickerPack stickerPack)
            throws InvalidPackException {
        if (TextUtils.isEmpty(stickerPack.identifier)) {
            throw new InvalidPackException(InvalidPackException.EMPTY_STRING, "sticker pack identifier is empty");
        }
        if (stickerPack.identifier.length() > CHAR_COUNT_MAX) {
            throw new InvalidPackException(InvalidPackException.STRING_TOO_LONG,
                    "sticker pack identifier cannot exceed " + CHAR_COUNT_MAX + " characters");
        }
        checkStringValidity(stickerPack.identifier);
        if (TextUtils.isEmpty(stickerPack.publisher)) {
            throw new InvalidPackException(InvalidPackException.EMPTY_STRING,
                    "sticker pack publisher is empty, sticker pack identifier:" + stickerPack.identifier);
        }
        if (stickerPack.publisher.length() > CHAR_COUNT_MAX) {
            throw new InvalidPackException(InvalidPackException.STRING_TOO_LONG, "sticker pack publisher cannot exceed "
                    + CHAR_COUNT_MAX + " characters, sticker pack identifier:" + stickerPack.identifier);
        }
        if (TextUtils.isEmpty(stickerPack.name)) {
            throw new InvalidPackException(InvalidPackException.EMPTY_STRING,
                    "sticker pack name is empty, sticker pack identifier:" + stickerPack.identifier);
        }
        if (stickerPack.name.length() > CHAR_COUNT_MAX) {
            throw new InvalidPackException(InvalidPackException.STRING_TOO_LONG, "sticker pack name cannot exceed "
                    + CHAR_COUNT_MAX + " characters, sticker pack identifier:" + stickerPack.identifier);
        }
        if (TextUtils.isEmpty(stickerPack.trayImageFile)) {
            throw new InvalidPackException(InvalidPackException.EMPTY_STRING,
                    "sticker pack tray id is empty, sticker pack identifier:" + stickerPack.identifier);
        }
        if (!TextUtils.isEmpty(stickerPack.androidPlayStoreLink)
                && !isValidWebsiteUrl(stickerPack.androidPlayStoreLink)) {
            throw new InvalidPackException(InvalidPackException.INVALID_URL,
                    "Make sure to include http or https in url links, android play store link is not a valid url: "
                            + stickerPack.androidPlayStoreLink);
        }
        if (!TextUtils.isEmpty(stickerPack.androidPlayStoreLink)
                && !isURLInCorrectDomain(stickerPack.androidPlayStoreLink, PLAY_STORE_DOMAIN)) {
            throw new InvalidPackException(InvalidPackException.INVALID_URL,
                    "android play store link should use play store domain: " + PLAY_STORE_DOMAIN);
        }
        if (!TextUtils.isEmpty(stickerPack.iosAppStoreLink) && !isValidWebsiteUrl(stickerPack.iosAppStoreLink)) {
            throw new InvalidPackException(InvalidPackException.INVALID_URL,
                    "Make sure to include http or https in url links, ios app store link is not a valid url: "
                            + stickerPack.iosAppStoreLink);
        }
        if (!TextUtils.isEmpty(stickerPack.iosAppStoreLink)
                && !isURLInCorrectDomain(stickerPack.iosAppStoreLink, APPLE_STORE_DOMAIN)
                && !isURLInCorrectDomain(stickerPack.iosAppStoreLink, LEGACY_APPLE_STORE_DOMAIN)) {
            throw new InvalidPackException(InvalidPackException.INVALID_URL,
                    "iOS app store link should use app store domain: " + APPLE_STORE_DOMAIN);
        }
        if (!TextUtils.isEmpty(stickerPack.licenseAgreementWebsite)
                && !isValidWebsiteUrl(stickerPack.licenseAgreementWebsite)) {
            throw new InvalidPackException(InvalidPackException.INVALID_URL,
                    "Make sure to include http or https in url links, license agreement link is not a valid url: "
                            + stickerPack.licenseAgreementWebsite);
        }
        if (!TextUtils.isEmpty(stickerPack.privacyPolicyWebsite)
                && !isValidWebsiteUrl(stickerPack.privacyPolicyWebsite)) {
            throw new InvalidPackException(InvalidPackException.INVALID_URL,
                    "Make sure to include http or https in url links, privacy policy link is not a valid url: "
                            + stickerPack.privacyPolicyWebsite);
        }
        if (!TextUtils.isEmpty(stickerPack.publisherWebsite) && !isValidWebsiteUrl(stickerPack.publisherWebsite)) {
            throw new InvalidPackException(InvalidPackException.INVALID_URL,
                    "Make sure to include http or https in url links, publisher website link is not a valid url: "
                            + stickerPack.publisherWebsite);
        }
        if (!TextUtils.isEmpty(stickerPack.publisherEmail)
                && !Patterns.EMAIL_ADDRESS.matcher(stickerPack.publisherEmail).matches()) {
            throw new InvalidPackException(InvalidPackException.INVALID_EMAIL,
                    "publisher email does not seem valid, email is: " + stickerPack.publisherEmail);
        }
        try {
            final byte[] bytes = StickerPackLoader.fetchStickerAsset(stickerPack.identifier, stickerPack.trayImageFile,
                    context);
            if (bytes.length > TRAY_IMAGE_FILE_SIZE_MAX_KB * ONE_KIBIBYTE) {
                throw new InvalidPackException(InvalidPackException.INCORRECT_IMAGE_SIZE,
                        "tray image should be less than " + TRAY_IMAGE_FILE_SIZE_MAX_KB + " KB, tray image file: "
                                + stickerPack.trayImageFile);
            }
            Bitmap bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
            if (bitmap.getHeight() > TRAY_IMAGE_DIMENSION_MAX || bitmap.getHeight() < TRAY_IMAGE_DIMENSION_MIN) {
                throw new InvalidPackException(InvalidPackException.INCORRECT_IMAGE_SIZE,
                        "tray image height should between " + TRAY_IMAGE_DIMENSION_MIN + " and "
                                + TRAY_IMAGE_DIMENSION_MAX + " pixels, current tray image height is "
                                + bitmap.getHeight() + ", tray image file: " + stickerPack.trayImageFile);
            }
            if (bitmap.getWidth() > TRAY_IMAGE_DIMENSION_MAX || bitmap.getWidth() < TRAY_IMAGE_DIMENSION_MIN) {
                throw new InvalidPackException(InvalidPackException.INCORRECT_IMAGE_SIZE,
                        "tray image width should be between " + TRAY_IMAGE_DIMENSION_MIN + " and "
                                + TRAY_IMAGE_DIMENSION_MAX + " pixels, current tray image width is " + bitmap.getWidth()
                                + ", tray image file: " + stickerPack.trayImageFile);
            }
        } catch (IOException e) {
            String trayFileName = stickerPack.trayImageFile.replace("_MZN_AD_", File.separator);
            trayFileName = trayFileName.replace("_MZN_FD_", File.separator);
            throw new InvalidPackException(InvalidPackException.FILE_NOT_FOUND,
                    "Cannot open tray image, " + trayFileName);
        }
        final List<Sticker> stickers = stickerPack.getStickers();
        if (stickers.size() < STICKER_SIZE_MIN || stickers.size() > STICKER_SIZE_MAX) {
            throw new InvalidPackException(InvalidPackException.OUTSIDE_ALLOWABLE_RANGE,
                    "sticker pack sticker count should be between 3 to 30 inclusive, it currently has "
                            + stickers.size() + ", sticker pack identifier:" + stickerPack.identifier);
        }
        for (final Sticker sticker : stickers) {
            validateSticker(context, stickerPack.identifier, sticker, stickerPack.animatedStickerPack);
        }
    }

    private static void validateSticker(@NonNull Context context, @NonNull final String identifier,
            @NonNull final Sticker sticker, final boolean animatedPack) throws InvalidPackException {
        if (sticker.emojis.size() > EMOJI_MAX_LIMIT) {
            throw new InvalidPackException(InvalidPackException.TOO_MANY_EMOJIS,
                    "emoji count exceed limit, sticker pack identifier:" + identifier + ", filename:"
                            + sticker.imageFileName);
        }
        if (sticker.emojis.size() < EMOJI_MIN_LIMIT) {
            throw new InvalidPackException(InvalidPackException.TOO_MANY_EMOJIS,
                    "To provide best user experience, please associate at least 1 emoji to this sticker, sticker pack identifier:"
                            + identifier + ", filename:" + sticker.imageFileName);
        }
        if (TextUtils.isEmpty(sticker.imageFileName)) {
            throw new InvalidPackException(InvalidPackException.EMPTY_STRING,
                    "no file path for sticker, sticker pack identifier:" + identifier);
        }
        validateStickerFile(context, identifier, sticker.imageFileName, animatedPack);
    }

    private static void validateStickerFile(@NonNull Context context, @NonNull String identifier,
            @NonNull final String fileName, final boolean animatedPack) throws InvalidPackException {
        try {
            final byte[] bytes = StickerPackLoader.fetchStickerAsset(identifier, fileName, context);
            final WebPInfo info = WebPInfo.parse(bytes);
            if (animatedPack) {
                validateAnimatedSticker(identifier, fileName, bytes.length, info);
            } else if (info.animated) {
                throw new InvalidPackException(InvalidPackException.ANIMATED_IMAGES_NOT_SUPPORTED,
                        "sticker is animated but the pack is not marked as animated (all stickers in a pack must be"
                                + " either static or animated), sticker pack identifier:" + identifier
                                + ", filename:" + fileName);
            } else if (bytes.length > STICKER_FILE_SIZE_LIMIT_KB * ONE_KIBIBYTE) {
                throw new InvalidPackException(InvalidPackException.IMAGE_TOO_BIG,
                        "sticker should be less than " + STICKER_FILE_SIZE_LIMIT_KB + "KB, sticker pack identifier:"
                                + identifier + ", filename:" + fileName);
            }
            /*
             * try {
             * Bitmap webPImage = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
             * if (webPImage.getHeight() != IMAGE_HEIGHT) {
             * throw new InvalidPackException(InvalidPackException.
             * INCORRECT_IMAGE_SIZE,"sticker height should be " + IMAGE_HEIGHT +
             * ", sticker pack identifier:" + identifier + ", filename:" + fileName);
             * }
             * if (webPImage.getWidth() != IMAGE_WIDTH) {
             * throw new InvalidPackException(InvalidPackException.
             * INCORRECT_IMAGE_SIZE,"sticker width should be " + IMAGE_WIDTH +
             * ", sticker pack identifier:" + identifier + ", filename:" + fileName);
             * }
             * // if (webPImage.getFrameCount() > 1) {
             * // throw new InvalidPackException(InvalidPackException.
             * ANIMATED_IMAGES_NOT_SUPPORTED,"sticker should be a static image, no animated sticker support at the moment, sticker pack identifier:"
             * + identifier + ", filename:" + fileName);
             * // }
             * } catch (IllegalArgumentException e) {
             * throw new InvalidPackException(InvalidPackException.
             * UNSUPPORTED_IMAGE_FORMAT,"Error parsing webp image, sticker pack identifier:"
             * + identifier + ", filename:" + fileName);
             * }
             */
        } catch (IOException e) {
            String stickerFileName = fileName.replace("_MZN_AD_", File.separator);
            stickerFileName = stickerFileName.replace("_MZN_FD_", File.separator);

            throw new InvalidPackException(InvalidPackException.FILE_NOT_FOUND,
                    "cannot open sticker file: sticker pack identifier:" + identifier + ", filename:" + stickerFileName
                            + "\n\n" + e.getMessage());
        }
    }

    private static void validateAnimatedSticker(@NonNull String identifier, @NonNull String fileName, int size,
            @NonNull WebPInfo info) throws InvalidPackException {
        final String where = ", sticker pack identifier:" + identifier + ", filename:" + fileName;
        if (!info.animated) {
            throw new InvalidPackException(InvalidPackException.STATIC_STICKER_IN_ANIMATED_PACK,
                    "sticker is static but the pack is animated (a pack cannot mix static and animated stickers)"
                            + where);
        }
        if (size > ANIMATED_STICKER_FILE_SIZE_LIMIT_BYTES) {
            throw new InvalidPackException(InvalidPackException.IMAGE_TOO_BIG,
                    "animated sticker should be less than 500KB, it is " + (size / 1024) + "KB" + where);
        }
        if (info.canvasWidth != IMAGE_WIDTH || info.canvasHeight != IMAGE_HEIGHT) {
            throw new InvalidPackException(InvalidPackException.INCORRECT_IMAGE_SIZE,
                    "animated sticker should be " + IMAGE_WIDTH + "x" + IMAGE_HEIGHT + ", it is " + info.canvasWidth
                            + "x" + info.canvasHeight + where);
        }
        if (info.frameCount < 1 || info.minFrameDurationMs < ANIMATED_FRAME_DURATION_MIN_MS) {
            throw new InvalidPackException(InvalidPackException.INVALID_ANIMATION,
                    "every animation frame must last at least " + ANIMATED_FRAME_DURATION_MIN_MS + "ms, the shortest"
                            + " frame here is " + info.minFrameDurationMs + "ms (" + info.frameCount + " frames)"
                            + where);
        }
        if (info.totalDurationMs > ANIMATED_TOTAL_DURATION_MAX_MS) {
            throw new InvalidPackException(InvalidPackException.INVALID_ANIMATION,
                    "animation must last at most " + (ANIMATED_TOTAL_DURATION_MAX_MS / 1000) + "s, it lasts "
                            + info.totalDurationMs + "ms" + where);
        }
    }

    /**
     * True if at least one sticker is an animated WebP. Used to infer the pack type when the caller
     * did not state it.
     */
    static boolean anyStickerAnimated(@NonNull Context context, @NonNull String identifier,
            @NonNull List<Sticker> stickers) throws InvalidPackException {
        for (Sticker sticker : stickers) {
            try {
                if (WebPInfo.parse(StickerPackLoader.fetchStickerAsset(identifier, sticker.imageFileName, context)).animated) {
                    return true;
                }
            } catch (IOException e) {
                throw new InvalidPackException(InvalidPackException.FILE_NOT_FOUND,
                        "cannot open sticker file: sticker pack identifier:" + identifier + ", filename:"
                                + sticker.imageFileName.replace("_MZN_AD_", File.separator).replace("_MZN_FD_",
                                        File.separator));
            }
        }
        return false;
    }

    private static void checkStringValidity(@NonNull String string) throws InvalidPackException {
        String pattern = "[\\w-.,'\\s]+"; // [a-zA-Z0-9_-.' ]
        if (!string.matches(pattern)) {
            throw new InvalidPackException(InvalidPackException.OTHER, string
                    + " contains invalid characters, allowed characters are a to z, A to Z, _ , ' - . and space character");
        }
        if (string.contains("..")) {
            throw new InvalidPackException(InvalidPackException.OTHER, string + " cannot contain ..");
        }
    }

    @SuppressWarnings("BooleanMethodIsAlwaysInverted")
    private static boolean isValidWebsiteUrl(String websiteUrl) throws InvalidPackException {
        try {
            new URL(websiteUrl);
        } catch (MalformedURLException e) {
            throw new InvalidPackException(InvalidPackException.INVALID_URL, "url: " + websiteUrl + " is malformed");
        }
        return URLUtil.isHttpUrl(websiteUrl) || URLUtil.isHttpsUrl(websiteUrl);

    }

    @SuppressWarnings("BooleanMethodIsAlwaysInverted")
    private static boolean isURLInCorrectDomain(String urlString, String domain) throws InvalidPackException {
        try {
            URL url = new URL(urlString);
            if (domain.equals(url.getHost())) {
                return true;
            }
        } catch (MalformedURLException e) {
            throw new InvalidPackException(InvalidPackException.INVALID_URL, "url: " + urlString + " is malformed");
        }
        return false;
    }
}
