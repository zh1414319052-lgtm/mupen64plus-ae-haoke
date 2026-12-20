/*
 * Mupen64PlusAE, an N64 emulator for the Android platform
 *
 * Copyright (C) 2013 Paul Lamb
 *
 * This file is part of Mupen64PlusAE.
 *
 * Mupen64PlusAE is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version.
 */
package paulscode.android.mupen64plusae.game;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.util.AttributeSet;
import android.view.View;

/**
 * Lightweight geometric 4:3 retro bezel overlay drawn exclusively over pillarbox/letterbox margins
 * around {@link GameSurface}. All Paints/Rects are pre-allocated to keep {@link #onDraw} allocation-free.
 */
public class RetroBezelView extends View {

    public static final String STYLE_NONE = "none";
    public static final String STYLE_CLASSIC_DARK = "classic_dark";
    public static final String STYLE_RETRO_N64 = "retro_n64";
    public static final String STYLE_CRT_CABINET = "crt_cabinet";

    private String mStyle = STYLE_NONE;
    private final Rect mViewport = new Rect();
    private final Paint mBgPaint = new Paint();
    private final Paint mPanelPaint = new Paint();
    private final Paint mBorderOuterPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mBorderInnerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mStripePaint = new Paint();
    private final Paint mAccentRed = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mAccentGreen = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mAccentBlue = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mAccentYellow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float mDp;

    public RetroBezelView(Context context) {
        this(context, null);
    }

    public RetroBezelView(Context context, AttributeSet attrs) {
        super(context, attrs);
        mDp = context.getResources().getDisplayMetrics().density;
        setClickable(false);
        setFocusable(false);

        mBgPaint.setStyle(Paint.Style.FILL);
        mPanelPaint.setStyle(Paint.Style.FILL);

        mBorderOuterPaint.setStyle(Paint.Style.STROKE);
        mBorderOuterPaint.setStrokeWidth(Math.max(2f, 2.5f * mDp));

        mBorderInnerPaint.setStyle(Paint.Style.STROKE);
        mBorderInnerPaint.setStrokeWidth(Math.max(1f, 1.2f * mDp));

        mStripePaint.setStyle(Paint.Style.STROKE);
        mStripePaint.setStrokeWidth(Math.max(1f, 1f * mDp));

        mAccentRed.setColor(0xCCE11D48);
        mAccentGreen.setColor(0xCC16A34A);
        mAccentBlue.setColor(0xCC2563EB);
        mAccentYellow.setColor(0xCCF59E0B);

        applyStylePalette();
    }

    public void setBezelStyle(String style) {
        String normalized = style != null ? style : STYLE_NONE;
        if (!normalized.equals(mStyle)) {
            mStyle = normalized;
            applyStylePalette();
        }
        setVisibility(STYLE_NONE.equals(mStyle) ? GONE : VISIBLE);
        invalidate();
    }

    public void setViewportRect(int left, int top, int right, int bottom) {
        if (mViewport.left != left || mViewport.top != top
                || mViewport.right != right || mViewport.bottom != bottom) {
            mViewport.set(left, top, right, bottom);
            if (!STYLE_NONE.equals(mStyle)) {
                invalidate();
            }
        }
    }

    private void applyStylePalette() {
        switch (mStyle) {
            case STYLE_RETRO_N64:
                mBgPaint.setColor(0xFF0E1420);
                mPanelPaint.setColor(0xFF151E30);
                mBorderOuterPaint.setColor(0xFF334155);
                mBorderInnerPaint.setColor(0xFF38BDF8);
                mStripePaint.setColor(0x2264748B);
                break;
            case STYLE_CRT_CABINET:
                mBgPaint.setColor(0xFF14110F);
                mPanelPaint.setColor(0xFF1E1916);
                mBorderOuterPaint.setColor(0xFF4B3F37);
                mBorderInnerPaint.setColor(0xFF8C735B);
                mStripePaint.setColor(0x26A8937E);
                break;
            case STYLE_CLASSIC_DARK:
            default:
                mBgPaint.setColor(0xFF0B0E14);
                mPanelPaint.setColor(0xFF141923);
                mBorderOuterPaint.setColor(0xFF2B3548);
                mBorderInnerPaint.setColor(0xFF475569);
                mStripePaint.setColor(0x1E94A3B8);
                break;
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (canvas == null || STYLE_NONE.equals(mStyle)) {
            return;
        }
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0 || mViewport.width() <= 0 || mViewport.height() <= 0) {
            return;
        }

        int vl = Math.max(0, mViewport.left);
        int vt = Math.max(0, mViewport.top);
        int vr = Math.min(w, mViewport.right);
        int vb = Math.min(h, mViewport.bottom);

        boolean hasLeft = vl > 4;
        boolean hasRight = (w - vr) > 4;
        boolean hasTop = vt > 4;
        boolean hasBottom = (h - vb) > 4;

        // Draw non-overlapping pillarbox/letterbox margins around the game screen
        if (hasLeft) {
            canvas.drawRect(0, 0, vl, h, mBgPaint);
            drawSideDecoration(canvas, 0, 0, vl, h, true);
        }
        if (hasRight) {
            canvas.drawRect(vr, 0, w, h, mBgPaint);
            drawSideDecoration(canvas, vr, 0, w, h, false);
        }
        if (hasTop) {
            canvas.drawRect(vl, 0, vr, vt, mBgPaint);
        }
        if (hasBottom) {
            canvas.drawRect(vl, vb, vr, h, mBgPaint);
        }

        // Crisp double-bevel frame strictly outside the game viewport
        if (hasLeft || hasRight || hasTop || hasBottom) {
            float outerOffset = 2f * mDp;
            canvas.drawRect(vl - outerOffset, vt - outerOffset, vr + outerOffset, vb + outerOffset, mBorderOuterPaint);
            canvas.drawRect(vl - 0.5f * mDp, vt - 0.5f * mDp, vr + 0.5f * mDp, vb + 0.5f * mDp, mBorderInnerPaint);
        }
    }

    private void drawSideDecoration(Canvas canvas, int left, int top, int right, int bottom, boolean isLeftSide) {
        int panelW = right - left;
        if (panelW < (int) (18 * mDp)) {
            return;
        }
        float inset = Math.min(8f * mDp, panelW * 0.14f);
        float pLeft = left + inset;
        float pRight = right - inset;
        float pTop = top + 12f * mDp;
        float pBottom = bottom - 12f * mDp;
        if (pRight > pLeft + 4f && pBottom > pTop + 20f) {
            canvas.drawRect(pLeft, pTop, pRight, pBottom, mPanelPaint);
        }

        if (STYLE_CRT_CABINET.equals(mStyle)) {
            float step = 6f * mDp;
            for (float y = pTop + step; y < pBottom - step; y += step) {
                canvas.drawLine(pLeft + 4f * mDp, y, pRight - 4f * mDp, y, mStripePaint);
            }
        } else if (STYLE_RETRO_N64.equals(mStyle)) {
            // Subtle N64 4-color vertical accent bar along the inner edge
            float barW = Math.min(3f * mDp, panelW * 0.08f);
            float barX = isLeftSide ? (right - inset - barW) : (left + inset);
            float segH = Math.min(22f * mDp, (pBottom - pTop) * 0.08f);
            float startY = (top + bottom) * 0.5f - segH * 2.2f;
            float gap = 3f * mDp;
            canvas.drawRect(barX, startY, barX + barW, startY + segH, mAccentRed);
            canvas.drawRect(barX, startY + segH + gap, barX + barW, startY + 2 * segH + gap, mAccentGreen);
            canvas.drawRect(barX, startY + 2 * (segH + gap), barX + barW, startY + 3 * segH + 2 * gap, mAccentBlue);
            canvas.drawRect(barX, startY + 3 * (segH + gap), barX + barW, startY + 4 * segH + 3 * gap, mAccentYellow);
        } else {
            // Classic dark subtle corner accents
            float r = 2.5f * mDp;
            float cx = (pLeft + pRight) * 0.5f;
            canvas.drawCircle(cx, pTop + 14f * mDp, r, mBorderOuterPaint);
            canvas.drawCircle(cx, pBottom - 14f * mDp, r, mBorderOuterPaint);
        }
    }
}
