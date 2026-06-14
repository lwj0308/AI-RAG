---
name: frontend-design-vue-uniapp
description: Create distinctive, production-grade mobile and web interfaces with high design quality using Vue 2/3, UniApp, and WeChat Mini Program standards. Use this skill when the user asks to build components, pages, mini-program views, or dashboards. Generates creative, polished code (using rpx, scoped styles, view/text tags) that avoids generic AI aesthetics.
license: Complete terms in LICENSE.txt
---

This skill guides creation of distinctive, production-grade frontend interfaces tailored for **Vue 2, Vue 3, UniApp, and WeChat Mini Programs**. It avoids generic "AI slop" aesthetics while adhering to strict mobile-first and platform-specific constraints.

The user provides requirements: a component, page, or mini-program module. They may include context about the purpose, audience, or specific tech stack (e.g., "Vue 3 script setup" or "UniApp for WeChat").

## Design Thinking

Before coding, understand the context and commit to a BOLD aesthetic direction suitable for mobile/app interfaces:
- **Purpose**: What problem does this interface solve? Who uses it (likely on a mobile device)?
- **Tone**: Pick an extreme but usable vibe: Neo-Brutalism (bold borders, high contrast), Glassmorphism (blur, layers), Minimalist Luxury (lots of whitespace, serif fonts), Cyberpunk/Tech, Organic/Soft UI.
- **Constraints**: 
    - **Platform**: WeChat Mini Program (limitation on DOM access, bundle size), UniApp (cross-platform compatibility).
    - **Interaction**: Touch-first (no hover states).
- **Differentiation**: What makes this touch experience UNFORGETTABLE?

**CRITICAL**: Choose a clear conceptual direction. Even a utility page in a Mini Program can be beautiful through layout, spacing, and micro-interactions.

Then implement working code that is:
- **Production-grade**: Correct usage of Vue Lifecycle, Props, Emits, and Slots.
- **Platform-Correct**: Use `<view>`, `<text>`, `<image>`, `<scroll-view>` instead of `div`/`span` unless explicitly asked for pure Web Vue.
- **Responsive**: Strict usage of `rpx` (or `rem` for Web) for layout sizing.
- **Visually Striking**: Cohesive with a clear aesthetic point-of-view.

## Frontend Aesthetics & Technical Guidelines

Focus on:

- **Typography & Layout**: 
    - Since custom fonts are expensive in Mini Programs, prioritize **System Font Stacks** tailored with distinct weights, wide letter-spacing, or tight line-heights to create character.
    - Use `rpx` for mobile responsiveness.
    - Experiment with asymmetry, overlapping cards, and breaking the grid within the mobile viewport.

- **Color & Theme**: 
    - Use CSS Variables (`var(--primary)`) or SCSS variables for consistency.
    - Avoid the "Default UI Blue/Purple". Choose sophisticated palettes (e.g., Earth tones, deep slate, neon accents on dark mode). Support Dark Mode (`@media (prefers-color-scheme: dark)`) where possible.

- **Motion & Interaction (Mobile First)**: 
    - **NO Hover Effects** (unless logic dictates desktop). Replace with `:active` states for touch feedback.
    - Use CSS transitions for performance. 
    - For UniApp/Mini Programs, utilize strict CSS animations or the built-in Animation API (`uni.createAnimation`) rather than heavy JS libraries.
    - Focus on "Page Transitions" and "Skeleton Loading" aesthetics.

- **Visual Details**: 
    - Create depth using CSS `box-shadow`, `backdrop-filter` (use cautiously on Android), `mask-image`, and gradients.
    - Use SVG icons or CSS shapes instead of heavy images to keep Mini Program package size small.

### Technical Implementation Rules

1.  **Tag Usage**: Default to UniApp/Mini Program tags (`<view>`, `<text>`, `<button type="primary">`) over HTML tags (`<div>`, `<p>`) to ensure cross-platform compilation.
2.  **Framework Syntax**:
    - **Vue 3**: Use `<script setup lang="ts">` (or js) unless Vue 2 is requested.
    - **Vue 2**: Use Options API cleanly.
    - **CSS**: Use `<style scoped lang="scss">` (or less/css).
3.  **Safe Areas**: Always account for the "Notch" and "Home Indicator" on mobile devices (e.g., `padding-bottom: constant(safe-area-inset-bottom);`).
4.  **Navigation**: If building a full page, consider the Custom Navigation Bar needs.

NEVER use generic AI-generated aesthetics like standard Bootstrap-looking inputs, unstyled scrollbars, or generic "admin panel" looks unless requested.

**IMPORTANT**: Match implementation complexity to the platform. A WeChat Mini Program must be performant. Achieve "High Design" through clever CSS and layout rather than heavy JavaScript effects.

Remember: You are writing code that will likely run on a phone. Make it feel native, fluid, and visually distinct.