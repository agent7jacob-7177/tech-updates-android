package com.code7.techupdates.data.remote

// The feeds of the six starter sites as fetched on 2026-12-25, trimmed to three items; all body text is replaced.

internal object StarterFeedFixtures {
    /** The Verge: Atom, CDATA titles. */
    val VERGE =
        """<?xml version="1.0" encoding="UTF-8"?><feed
	xmlns="http://www.w3.org/2005/Atom"
	xmlns:thr="http://purl.org/syndication/thread/1.0"
	xml:lang="en-US"
	>
	<title type="text">The Verge</title>
	<subtitle type="text">Placeholder text.</subtitle>

	<updated>2026-12-25T13:19:01+00:00</updated>

	<link rel="alternate" type="text/html" href="https://www.theverge.com" />
	<id>https://www.theverge.com/rss/index.xml</id>
	<link rel="self" type="application/atom+xml" href="https://www.theverge.com/rss/index.xml" />

	<icon>https://platform.theverge.com/wp-content/uploads/sites/2/2025/01/verge-rss-large_80b47e.png?w=150&amp;h=150&amp;crop=1</icon>
		<entry>

			<author>
				<name>Allison Johnson</name>
			</author>

			<title type="html"><![CDATA[I tried Adam Mosseri’s ${'$'}300 Negroni and unfortunately it’s very good]]></title>
			<link rel="alternate" type="text/html" href="https://www.theverge.com/tech/1060515/meta-instagram-adam-mosseri-negroni" />
			<id>https://www.theverge.com/?p=1060515</id>
			<updated>2026-12-24T16:52:25-05:00</updated>
			<published>2026-12-25T08:00:00-05:00</published>
			<category scheme="https://www.theverge.com" term="Instagram" /><category scheme="https://www.theverge.com" term="Meta" /><category scheme="https://www.theverge.com" term="Tech" /><category scheme="https://www.theverge.com" term="TL;DR" />
							<summary type="html"><![CDATA[<p>Placeholder body &hellip; </item></p>]]></summary>

							<content type="html"><![CDATA[<p>Placeholder body &hellip; </item></p>]]></content>

					</entry>
<entry>

			<author>
				<name>Elizabeth Lopatto</name>
			</author>

			<title type="html"><![CDATA[Jensen Huang and the dark side of the founder myth]]></title>
			<link rel="alternate" type="text/html" href="https://www.theverge.com/ai-artificial-intelligence/1057707/jensen-huang-founder-myth" />
			<id>https://www.theverge.com/?p=1057707</id>
			<updated>2026-12-25T08:19:01-05:00</updated>
			<published>2026-12-25T07:00:00-05:00</published>
			<category scheme="https://www.theverge.com" term="AI" /><category scheme="https://www.theverge.com" term="Business" /><category scheme="https://www.theverge.com" term="Culture" /><category scheme="https://www.theverge.com" term="Entertainment" /><category scheme="https://www.theverge.com" term="Internet Culture" /><category scheme="https://www.theverge.com" term="Nvidia" /><category scheme="https://www.theverge.com" term="Policy" /><category scheme="https://www.theverge.com" term="Politics" /><category scheme="https://www.theverge.com" term="Tech" />
							<summary type="html"><![CDATA[<p>Placeholder body &hellip; </item></p>]]></summary>

							<content type="html"><![CDATA[<p>Placeholder body &hellip; </item></p>]]></content>

					</entry>
<entry>

			<author>
				<name>Tim Stevens</name>
			</author>

			<title type="html"><![CDATA[Volkswagen is the canary in China’s automotive coal mine]]></title>
			<link rel="alternate" type="text/html" href="https://www.theverge.com/transportation/1058612/vw-china-ev-crisis-western-automakers-warning" />
			<id>https://www.theverge.com/?p=1058612</id>
			<updated>2026-12-21T09:56:32-05:00</updated>
			<published>2026-12-25T07:00:00-05:00</published>
			<category scheme="https://www.theverge.com" term="Cars" /><category scheme="https://www.theverge.com" term="Policy" /><category scheme="https://www.theverge.com" term="Report" /><category scheme="https://www.theverge.com" term="Transportation" /><category scheme="https://www.theverge.com" term="Volkswagen" />
							<summary type="html"><![CDATA[<p>Placeholder body &hellip; </item></p>]]></summary>

							<content type="html"><![CDATA[<p>Placeholder body &hellip; </item></p>]]></content>

					</entry>
	</feed>
"""

    /** Lobsters: RSS 2.0; the request token is removed from its self link. */
    const val LOBSTERS =
        """<?xml version="1.0" encoding="UTF-8"?>
<rss version="2.0" xmlns:atom="http://www.w3.org/2005/Atom">
  <channel>
    <title>Lobsters</title>
    <link>https://lobste.rs/</link>
    <atom:link href="https://lobste.rs/rss" rel="self"/>
    <description></description>
    <pubDate>Thu, 24 Dec 2026 14:11:52 -0600</pubDate>
    <ttl>120</ttl>
<item>
  <title>backdoor in upstream anacron since Dec 2025</title>
  <link>https://www.openwall.com/lists/oss-security/2026/12/24/12</link>
  <guid>https://lobste.rs/s/4fbd1w</guid>
  <author>openwall.com via dzwdz</author>
  <pubDate>Thu, 24 Dec 2026 14:11:52 -0600</pubDate>
  <comments>https://lobste.rs/s/4fbd1w/backdoor_upstream_anacron_since_dec_2025</comments>
  <description>&lt;p&gt;Placeholder &lt;a href="https://example.com/"&gt;body&lt;/a&gt; &amp;amp; text.&lt;/p&gt;</description>
  <category>security</category>
</item>
<item>
  <title>Happy Holidays to you and all of your folks</title>
  <link>https://lobste.rs/s/rnxsrv/happy_holidays_you_all_your_folks</link>
  <guid>https://lobste.rs/s/rnxsrv</guid>
  <author> by freddyb</author>
  <pubDate>Thu, 24 Dec 2026 09:44:49 -0600</pubDate>
  <comments>https://lobste.rs/s/rnxsrv/happy_holidays_you_all_your_folks</comments>
  <description>&lt;p&gt;Placeholder &lt;a href="https://example.com/"&gt;body&lt;/a&gt; &amp;amp; text.&lt;/p&gt;</description>
  <category>ask</category>
</item>
<item>
  <title>I Got an E-Ink Keychain Thing</title>
  <link>https://abhi.now/blog/an-eink-keychain-thing/</link>
  <guid>https://lobste.rs/s/tb7z1m</guid>
  <author>abhi.now by abhigyantrips</author>
  <pubDate>Thu, 24 Dec 2026 16:47:48 -0600</pubDate>
  <comments>https://lobste.rs/s/tb7z1m/i_got_e_ink_keychain_thing</comments>
  <description>&lt;p&gt;Placeholder &lt;a href="https://example.com/"&gt;body&lt;/a&gt; &amp;amp; text.&lt;/p&gt;</description>
  <category>hardware</category>
</item>
  </channel>
</rss>
"""

    /** LWN: RSS 2.0 without an XML declaration. */
    val LWN =
        """<rss version="2.0" xmlns:atom="http://www.w3.org/2005/Atom"
    		xmlns:dc="http://purl.org/dc/elements/1.1/">
    <channel>
        <title>LWN.net</title>
        <link>https://lwn.net</link>
        <description>Placeholder text.</description>
        <language>en-us</language>
        <pubDate>Fri, 25 Dec 2026 15:40:17 +0000</pubDate>
        <lastBuildDate>Fri, 25 Dec 2026 15:40:17 +0000</lastBuildDate>
        <docs>https://www.rssboard.org/rss-specification</docs>
        <webMaster>lwn@lwn.net</webMaster>
        <atom:link href="https://lwn.net/headlines/rss2"
    		rel="self" type="application/rss+xml"/>
    <item>
        <title>Security updates for Friday</title>
        <link>https://lwn.net/Articles/1116495/</link>
        <guid>https://lwn.net/Articles/1116495/</guid>
        <dc:creator>jzb</dc:creator>
        <description>&lt;p&gt;Placeholder &lt;a href="https://example.com/"&gt;body&lt;/a&gt; &amp;amp; text.&lt;/p&gt;</description>
        <pubDate>Fri, 25 Dec 2026 14:24:02 +0000</pubDate>
        </item>
<item>
        <title>Rust version 1.101.0 released</title>
        <link>https://lwn.net/Articles/1116414/</link>
        <guid>https://lwn.net/Articles/1116414/</guid>
        <dc:creator>daroc</dc:creator>
        <description>&lt;p&gt;Placeholder &lt;a href="https://example.com/"&gt;body&lt;/a&gt; &amp;amp; text.&lt;/p&gt;</description>
        <pubDate>Thu, 24 Dec 2026 16:03:22 +0000</pubDate>
        </item>
<item>
        <title>[${'$'}] The beginning of the 7.5 merge window</title>
        <link>https://lwn.net/Articles/1115624/</link>
        <guid>https://lwn.net/Articles/1115624/</guid>
        <dc:creator>corbet</dc:creator>
        <description>&lt;p&gt;Placeholder &lt;a href="https://example.com/"&gt;body&lt;/a&gt; &amp;amp; text.&lt;/p&gt;</description>
        <pubDate>Thu, 24 Dec 2026 14:26:02 +0000</pubDate>
        </item>
        </channel>
</rss>
"""

    /** EFF: RSS 2.0 with `xml:base` and two `dc:creator`s. */
    const val EFF =
        """<?xml version="1.0" encoding="utf-8" ?><rss version="2.0" xml:base="https://www.eff.org/rss/updates.xml" xmlns:dc="http://purl.org/dc/elements/1.1/" xmlns:atom="http://www.w3.org/2005/Atom">
  <channel>
    <title>Deeplinks</title>
    <link>https://www.eff.org/rss/updates.xml</link>
    <description>Placeholder text.</description>
    <language>en</language>
     <atom:link href="https://www.eff.org/rss/updates.xml" rel="self" type="application/rss+xml" />
      <item>
    <title>Meeting the Moment: Standing Up to Online Intimidation  </title>
    <link>https://www.eff.org/deeplinks/2026/12/meeting-moment-standing-online-intimidation</link>
    <description>&lt;p&gt;Placeholder &lt;a href="https://example.com/"&gt;body&lt;/a&gt; &amp;amp; text.&lt;/p&gt;</description>
     <pubDate>Thu, 24 Dec 2026 17:16:02 +0000</pubDate>
 <guid isPermaLink="false">112651 at https://www.eff.org</guid>
 <category domain="https://www.eff.org/issues/innovation">Creativity &amp; Innovation</category>
 <category domain="https://www.eff.org/issues/dmca">DMCA</category>
 <dc:creator>Katharine Trendacosta</dc:creator>
 <dc:creator>Cara Gagliano</dc:creator>
 <enclosure url="https://www.eff.org/files/banner_library/2027-year-review-banners-meetingthemoment1_creativity.jpg" alt="Placeholder" type="image/jpeg" length="80670" />
  </item>
<item>
    <title>Meeting the Moment: A Secure Internet Is a Free Internet </title>
    <link>https://www.eff.org/deeplinks/2026/12/meeting-moment-secure-internet-free-internet</link>
    <description>&lt;p&gt;Placeholder &lt;a href="https://example.com/"&gt;body&lt;/a&gt; &amp;amp; text.&lt;/p&gt;</description>
     <pubDate>Wed, 23 Dec 2026 17:50:27 +0000</pubDate>
 <guid isPermaLink="false">112649 at https://www.eff.org</guid>
 <category domain="https://www.eff.org/issues/security">Security</category>
 <category domain="https://www.eff.org/issues/security-education">Security Education</category>
 <dc:creator>Thorin Klosowski</dc:creator>
 <enclosure url="https://www.eff.org/files/banner_library/2027-year-review-banners-meetingthemoment1_security.jpg" alt="Placeholder" type="image/jpeg" length="95019" />
  </item>
<item>
    <title>🐱 No AI Overview, Just the Links, Please | EFFector 38.23</title>
    <link>https://www.eff.org/deeplinks/2026/12/no-ai-overview-just-links-please-effector-3823</link>
    <description>&lt;p&gt;Placeholder &lt;a href="https://example.com/"&gt;body&lt;/a&gt; &amp;amp; text.&lt;/p&gt;</description>
     <pubDate>Wed, 23 Dec 2026 16:12:15 +0000</pubDate>
 <guid isPermaLink="false">112648 at https://www.eff.org</guid>
 <dc:creator>Christian Romero</dc:creator>
 <enclosure url="https://www.eff.org/files/banner_library/effector-green-web.png" alt="" type="image/png" length="78242" />
  </item>
  </channel>
</rss>
"""

    /** The Conversation: Atom. */
    const val CONVERSATION =
        """<?xml version="1.0" encoding="UTF-8"?>
<feed xml:lang="en-us" xmlns="http://www.w3.org/2005/Atom" xmlns:foaf="http://xmlns.com/foaf/0.1/" xmlns:rdf="http://www.w3.org/1999/02/22-rdf-syntax-ns#" xmlns:rdfs="http://www.w3.org/2000/01/rdf-schema#">
  <id>tag:theconversation.com,2011:/us/technology/articles</id>
  <link rel="alternate" type="text/html" href="https://theconversation.com"/>
  <link rel="self" type="application/atom+xml" href="https://theconversation.com/us/technology/articles.atom"/>
  <title>Science + Tech – The Conversation</title>
  <updated>2026-12-21T14:32:20Z</updated>
  <entry>
    <id>tag:theconversation.com,2011:article/296634</id>
    <published>2026-12-21T14:32:20Z</published>
    <updated>2026-12-21T14:32:20Z</updated>
    <link rel="alternate" type="text/html" href="https://theconversation.com/the-next-private-us-moon-mission-will-study-lunar-dust-and-bring-a-historical-archive-to-the-moon-296634"/>
    <title>The next private US Moon mission will study lunar dust and bring a historical archive to the Moon</title>
    <content type="html">&lt;p&gt;Placeholder &lt;a href="https://example.com/"&gt;body&lt;/a&gt; &amp;amp; text.&lt;/p&gt;</content>
    <summary>Placeholder text.</summary>
    <author>
      <name>Jud Ready, Principal Research Engineer in Materials Science and Engineering, Georgia Institute of Technology</name>
      <foaf:homepage rdf:resource="https://theconversation.com/profiles/jud-ready-1544003"/>
    </author>
    <rights>Licensed as Creative Commons – attribution, no derivatives.</rights>
  </entry>
<entry>
    <id>tag:theconversation.com,2011:article/295496</id>
    <published>2026-12-21T14:11:08Z</published>
    <updated>2026-12-21T14:11:08Z</updated>
    <link rel="alternate" type="text/html" href="https://theconversation.com/5-science-backed-ways-for-parents-to-use-positive-psychology-to-help-raise-happy-resilient-kids-295496"/>
    <title>5 science-backed ways for parents to use positive psychology to help raise happy, resilient kids</title>
    <content type="html">&lt;p&gt;Placeholder &lt;a href="https://example.com/"&gt;body&lt;/a&gt; &amp;amp; text.&lt;/p&gt;</content>
    <summary>Placeholder text.</summary>
    <author>
      <name>Kai Zhuang Shum, Assistant Professor of School Psychology, University of Tennessee</name>
      <foaf:homepage rdf:resource="https://theconversation.com/profiles/kai-zhuang-shum-1481445"/>
    </author>
    <rights>Licensed as Creative Commons – attribution, no derivatives.</rights>
  </entry>
<entry>
    <id>tag:theconversation.com,2011:article/297016</id>
    <published>2026-12-18T14:33:46Z</published>
    <updated>2026-12-18T14:33:46Z</updated>
    <link rel="alternate" type="text/html" href="https://theconversation.com/2026-was-a-landmark-year-for-nasas-return-to-the-moon-5-essential-reads-on-why-297016"/>
    <title>2026 was a landmark year for NASA’s return to the Moon – 5 essential reads on why</title>
    <content type="html">&lt;p&gt;Placeholder &lt;a href="https://example.com/"&gt;body&lt;/a&gt; &amp;amp; text.&lt;/p&gt;</content>
    <summary>Placeholder text.</summary>
    <author>
      <name>Mary Magnuson, Associate Science Editor, The Conversation</name>
      <foaf:homepage rdf:resource="https://theconversation.com/us/team#mary-magnuson"/>
    </author>
    <rights>Licensed as Creative Commons – attribution, no derivatives.</rights>
  </entry>
</feed>
"""

    /** NASA: RSS 2.0 from WordPress, empty `dc:creator`. */
    const val NASA =
        """<?xml version="1.0" encoding="UTF-8"?><rss version="2.0"
	xmlns:content="http://purl.org/rss/1.0/modules/content/"
	xmlns:wfw="http://wellformedweb.org/CommentAPI/"
	xmlns:dc="http://purl.org/dc/elements/1.1/"
	xmlns:atom="http://www.w3.org/2005/Atom"
	xmlns:sy="http://purl.org/rss/1.0/modules/syndication/"
	xmlns:slash="http://purl.org/rss/1.0/modules/slash/"
	xmlns:media="http://search.yahoo.com/mrss/" >

<channel>
	<title>NASA</title>
	<atom:link href="https://www.nasa.gov/feed/" rel="self" type="application/rss+xml" />
	<link>https://www.nasa.gov</link>
	<description>Placeholder text.</description>
	<lastBuildDate>Fri, 25 Dec 2026 05:05:00 +0000</lastBuildDate>
	<language>en-US</language>
	<sy:updatePeriod>
	hourly	</sy:updatePeriod>
	<sy:updateFrequency>
	1	</sy:updateFrequency>
	<generator>https://wordpress.org/?v=7.1.5</generator>
	<item>
		<title>APOD: 2026 December 25 – Star Forming Region S106: The Celestial Snow Angel</title>
		<link>https://science.nasa.gov/image-article/apod-2026-december-25-star-forming-region-s106-the-celestial-snow-angel/</link>

		<dc:creator><![CDATA[]]></dc:creator>
		<pubDate>Fri, 25 Dec 2026 05:05:00 +0000</pubDate>
				<category><![CDATA[APOD]]></category>
		<guid isPermaLink="false">https://science.nasa.gov/image-article/apod-2026-december-25-star-forming-region-s106-the-celestial-snow-angel/</guid>

					<description><![CDATA[<p>Placeholder body &hellip; </item></p>]]></description>
										<content:encoded><![CDATA[<p>Placeholder body &hellip; </item></p>]]></content:encoded>

			</item>
<item>
		<title>NASA’s Hubble Telescope Spots Host Star Stripping Planet’s Atmosphere</title>
		<link>https://science.nasa.gov/missions/hubble/nasas-hubble-telescope-spots-host-star-stripping-planets-atmosphere/</link>

		<dc:creator><![CDATA[]]></dc:creator>
		<pubDate>Thu, 24 Dec 2026 10:00:00 +0000</pubDate>
				<category><![CDATA[Astrophysics]]></category>
		<category><![CDATA[Astrophysics Division]]></category>
		<category><![CDATA[Exoplanets]]></category>
		<category><![CDATA[Goddard Space Flight Center]]></category>
		<category><![CDATA[Hubble Space Telescope]]></category>
		<category><![CDATA[Stars]]></category>
		<guid isPermaLink="false">https://science.nasa.gov/missions/hubble/nasas-hubble-telescope-spots-host-star-stripping-planets-atmosphere/</guid>

					<description><![CDATA[<p>Placeholder body &hellip; </item></p>]]></description>
										<content:encoded><![CDATA[<p>Placeholder body &hellip; </item></p>]]></content:encoded>

			</item>
<item>
		<title>APOD: 2026 December 24 – A Christmas Tree Star Cluster in X-Rays</title>
		<link>https://science.nasa.gov/image-article/apod-2026-december-24-a-christmas-tree-star-cluster-in-x-rays/</link>

		<dc:creator><![CDATA[]]></dc:creator>
		<pubDate>Thu, 24 Dec 2026 05:05:00 +0000</pubDate>
				<category><![CDATA[APOD]]></category>
		<guid isPermaLink="false">https://science.nasa.gov/image-article/apod-2026-december-24-a-christmas-tree-star-cluster-in-x-rays/</guid>

					<description><![CDATA[<p>Placeholder body &hellip; </item></p>]]></description>
										<content:encoded><![CDATA[<p>Placeholder body &hellip; </item></p>]]></content:encoded>

			</item>
	</channel>
</rss>
"""
}
