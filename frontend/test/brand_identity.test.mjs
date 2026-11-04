import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import React from 'react';
import { renderToString } from 'react-dom/server';
import { transformWithOxc } from 'vite';

describe('PlacementDesk — Professional Brand Identity, Logo & Favicon Verification', () => {
  const __filename = fileURLToPath(import.meta.url);
  const __dirname = path.dirname(__filename);
  const frontendRoot = path.resolve(__dirname, '..');
  const tempDir = path.resolve(frontendRoot, 'test/.test-cache-a11y');

  async function compileModule(relPath, baseName) {
    if (!fs.existsSync(tempDir)) {
      fs.mkdirSync(tempDir, { recursive: true });
    }
    const fullPath = path.resolve(frontendRoot, relPath);
    let src = fs.readFileSync(fullPath, 'utf8');
    src = src.replace(/import\s+['"][^'"]+\.css['"];?/g, '// css omitted');

    const transformed = await transformWithOxc(src, baseName);
    const compiledPath = path.join(tempDir, baseName.replace(/\.jsx$/, '.mjs'));
    fs.writeFileSync(compiledPath, transformed.code, 'utf8');
    return import('file:///' + compiledPath.replace(/\\/g, '/'));
  }

  let BrandLogoModule;
  let BrandLogo;
  let BrandEmblemMark;

  it('Loads BrandLogo component without syntax or import errors', async () => {
    BrandLogoModule = await compileModule('src/components/Brand/BrandLogo.jsx', 'BrandLogo.jsx');
    BrandLogo = BrandLogoModule.default;
    BrandEmblemMark = BrandLogoModule.BrandEmblemMark;
    assert.ok(BrandLogo, 'BrandLogo component should be exported as default');
    assert.ok(BrandEmblemMark, 'BrandEmblemMark component should be exported');
  });

  it('BrandLogo renders full variant with emblem badge, wordmark, and role tag', () => {
    const html = renderToString(
      React.createElement(BrandLogo, {
        variant: 'full',
        size: 'md',
        roleTag: 'TPO Workspace',
      })
    );

    assert.ok(html.includes('brand-logo--md'), 'Should have size md modifier class');
    assert.ok(html.includes('brand-logo--full'), 'Should have variant full modifier class');
    assert.ok(html.includes('Placement'), 'Should contain main brand name Placement');
    assert.ok(html.includes('Desk'), 'Should contain accent brand name Desk');
    assert.ok(html.includes('TPO Workspace'), 'Should contain role tag TPO Workspace');
    assert.ok(html.includes('role="img"'), 'Should have semantic role="img" for accessibility');
    assert.ok(
      html.includes('aria-label="PlacementDesk — TPO Workspace"'),
      'Should have comprehensive accessible label'
    );
  });

  it('BrandLogo renders icon-only variant without text block', () => {
    const html = renderToString(
      React.createElement(BrandLogo, {
        variant: 'icon',
        size: 'sm',
      })
    );

    assert.ok(html.includes('brand-logo--icon'), 'Should have icon variant class');
    assert.ok(html.includes('brand-logo__badge'), 'Should include emblem badge');
    assert.ok(!html.includes('brand-logo__info'), 'Icon variant must not render text container');
  });

  it('BrandEmblemMark renders scalable SVG with mortarboard diamond and career ascent steps', () => {
    const html = renderToString(React.createElement(BrandEmblemMark, {}));

    assert.ok(html.includes('viewBox="0 0 32 32"'), 'Should have standard 32x32 coordinate grid');
    assert.ok(html.includes('pdLogoBg'), 'Should use brand burgundy/wine gradient definitions');
    assert.ok(html.includes('pdCapGrad'), 'Should define cap diamond gradient');
    assert.ok(html.includes('aria-hidden="true"'), 'Raw SVG emblem should be marked aria-hidden');
  });

  it('index.html contains complete production metadata, canonical link, and theme colors', () => {
    const indexHtml = fs.readFileSync(path.resolve(frontendRoot, 'index.html'), 'utf8');

    // Title & Canonical
    assert.ok(
      indexHtml.includes('<title>PlacementDesk — University Placement Management Platform</title>'),
      'Should have professional page title'
    );
    assert.ok(
      indexHtml.includes('<link rel="canonical" href="https://placementdesk.vercel.app/" />'),
      'Should include canonical URL'
    );
    assert.ok(
      indexHtml.includes('name="description"'),
      'Should include meta description tag'
    );

    // Theme Colors
    assert.ok(
      indexHtml.includes('content="#590D2B"'),
      'Should specify light mode brand wine theme-color (#590D2B)'
    );
    assert.ok(
      indexHtml.includes('content="#0b0f19"'),
      'Should specify dark mode obsidian theme-color (#0b0f19)'
    );

    // Favicons & App Icons
    assert.ok(indexHtml.includes('href="/favicon.svg"'), 'Should link SVG favicon');
    assert.ok(indexHtml.includes('href="/favicon-32x32.png"'), 'Should link 32x32 PNG favicon');
    assert.ok(indexHtml.includes('href="/favicon-16x16.png"'), 'Should link 16x16 PNG favicon');
    assert.ok(indexHtml.includes('href="/favicon.ico"'), 'Should link legacy favicon.ico');
    assert.ok(indexHtml.includes('href="/apple-touch-icon.png"'), 'Should link apple-touch-icon');
    assert.ok(indexHtml.includes('href="/site.webmanifest"'), 'Should link site.webmanifest');

    // Open Graph
    assert.ok(indexHtml.includes('property="og:site_name" content="PlacementDesk"'), 'og:site_name');
    assert.ok(indexHtml.includes('property="og:type" content="website"'), 'og:type');
    assert.ok(indexHtml.includes('property="og:image" content="https://placementdesk.vercel.app/og-image.png"'), 'og:image');
    assert.ok(indexHtml.includes('property="og:image:width" content="1200"'), 'og:image:width');
    assert.ok(indexHtml.includes('property="og:image:height" content="630"'), 'og:image:height');

    // Twitter Card
    assert.ok(indexHtml.includes('name="twitter:card" content="summary_large_image"'), 'twitter:card');
    assert.ok(indexHtml.includes('name="twitter:image" content="https://placementdesk.vercel.app/og-image.png"'), 'twitter:image');
  });

  it('Public directory contains all required brand assets with valid headers and non-zero sizes', () => {
    const publicDir = path.resolve(frontendRoot, 'public');

    // Verify SVG Favicon
    const svgPath = path.join(publicDir, 'favicon.svg');
    assert.ok(fs.existsSync(svgPath), 'favicon.svg must exist');
    const svgContent = fs.readFileSync(svgPath, 'utf8');
    assert.ok(svgContent.includes('pdFavBgLight'), 'favicon.svg must define light theme gradient');
    assert.ok(svgContent.includes('prefers-color-scheme: dark'), 'favicon.svg must have responsive dark theme styles');

    // Verify PNG magic bytes: [0x89, 0x50, 0x4E, 0x47]
    const pngFiles = [
      { name: 'favicon-16x16.png', minSize: 200 },
      { name: 'favicon-32x32.png', minSize: 400 },
      { name: 'apple-touch-icon.png', minSize: 1000 },
      { name: 'android-chrome-192x192.png', minSize: 1000 },
      { name: 'android-chrome-512x512.png', minSize: 2000 },
      { name: 'og-image.png', minSize: 20000 },
    ];

    for (const { name, minSize } of pngFiles) {
      const filePath = path.join(publicDir, name);
      assert.ok(fs.existsSync(filePath), `${name} must exist`);
      const stat = fs.statSync(filePath);
      assert.ok(stat.size >= minSize, `${name} size (${stat.size}B) must be >= ${minSize}B`);

      const fd = fs.openSync(filePath, 'r');
      const magic = Buffer.alloc(4);
      fs.readSync(fd, magic, 0, 4, 0);
      fs.closeSync(fd);
      assert.deepEqual(
        Array.from(magic),
        [0x89, 0x50, 0x4e, 0x47],
        `${name} must start with standard PNG magic header`
      );
    }

    // Verify ICO magic bytes: [0x00, 0x00, 0x01, 0x00]
    const icoPath = path.join(publicDir, 'favicon.ico');
    assert.ok(fs.existsSync(icoPath), 'favicon.ico must exist');
    const icoBuf = fs.readFileSync(icoPath);
    assert.equal(icoBuf.readUInt16LE(0), 0, 'ICO reserved field must be 0');
    assert.equal(icoBuf.readUInt16LE(2), 1, 'ICO type must be 1 (icon)');
    assert.equal(icoBuf.readUInt16LE(4), 2, 'ICO count must be 2 (16x16 & 32x32)');

    // Verify site.webmanifest
    const manifestPath = path.join(publicDir, 'site.webmanifest');
    assert.ok(fs.existsSync(manifestPath), 'site.webmanifest must exist');
    const manifest = JSON.parse(fs.readFileSync(manifestPath, 'utf8'));
    assert.equal(manifest.short_name, 'PlacementDesk');
    assert.equal(manifest.theme_color, '#590D2B');
    assert.ok(Array.isArray(manifest.icons) && manifest.icons.length >= 3, 'Must declare at least 3 icon sizes');
  });

  it('No leftover default Vite or React starter branding assets exist in public/ or src/assets/', () => {
    const publicDir = path.resolve(frontendRoot, 'public');
    const assetsDir = path.resolve(frontendRoot, 'src/assets');

    // Default starter files that should NOT exist
    const forbiddenFiles = [
      path.join(publicDir, 'icons.svg'),
      path.join(assetsDir, 'vite.svg'),
      path.join(assetsDir, 'react.svg'),
      path.join(assetsDir, 'hero.png'),
    ];

    for (const file of forbiddenFiles) {
      assert.ok(!fs.existsSync(file), `Starter asset ${path.basename(file)} must not exist in production build`);
    }
  });
});
