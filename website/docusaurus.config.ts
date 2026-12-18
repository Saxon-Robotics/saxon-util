import {themes as prismThemes} from 'prism-react-renderer';
import type {Config} from '@docusaurus/types';
import type * as Preset from '@docusaurus/preset-classic';

const repoUrl = 'https://github.com/Saxon-Robotics/saxon-util';

const config: Config = {
  title: 'saxon-util',
  tagline: 'FRC utility classes from Saxon Robotics',
  favicon: 'img/logo.svg',

  future: {
    v4: true,
  },

  // GitHub Pages address: https://saxon-robotics.github.io/saxon-util/
  url: 'https://saxon-robotics.github.io',
  baseUrl: '/saxon-util/',
  organizationName: 'Saxon-Robotics',
  projectName: 'saxon-util',
  trailingSlash: false,

  onBrokenLinks: 'throw',
  onBrokenAnchors: 'throw',

  // Treat .md files as plain Markdown, so Java generics like Motor<T> are safe to write.
  markdown: {
    format: 'detect',
  },

  i18n: {
    defaultLocale: 'en',
    locales: ['en'],
  },

  presets: [
    [
      'classic',
      {
        docs: {
          routeBasePath: '/',
          sidebarPath: './sidebars.ts',
          editUrl: `${repoUrl}/tree/main/website/`,
        },
        blog: false,
        theme: {
          customCss: './src/css/custom.css',
        },
      } satisfies Preset.Options,
    ],
  ],

  themes: [
    [
      '@easyops-cn/docusaurus-search-local',
      {
        hashed: true,
        indexBlog: false,
        docsRouteBasePath: '/',
      },
    ],
  ],

  themeConfig: {
    colorMode: {
      respectPrefersColorScheme: true,
    },
    navbar: {
      title: 'saxon-util',
      logo: {alt: 'saxon-util', src: 'img/logo.svg'},
      items: [
        {type: 'docSidebar', sidebarId: 'docs', position: 'left', label: 'Docs'},
        // Javadoc, generated into static/api by `gradlew docsApi`
        {href: 'pathname:///api/index.html', label: 'API', position: 'left'},
        {href: repoUrl, label: 'GitHub', position: 'right'},
      ],
    },
    prism: {
      theme: prismThemes.github,
      darkTheme: prismThemes.dracula,
      additionalLanguages: ['java', 'groovy', 'bash'],
    },
  } satisfies Preset.ThemeConfig,
};

export default config;
