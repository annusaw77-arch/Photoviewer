import React, { useEffect, useMemo, useState } from 'react';
import {
  ActivityIndicator, Alert, FlatList, Image, KeyboardAvoidingView, Modal,
  Platform, Pressable, RefreshControl, ScrollView, StatusBar, StyleSheet,
  Text, TextInput, View,
} from 'react-native';
import { StatusBar as ExpoStatusBar } from 'expo-status-bar';
import * as ImagePicker from 'expo-image-picker';
import { VideoView, useVideoPlayer } from 'expo-video';
import { Ionicons } from '@expo/vector-icons';
import { Session, User } from '@supabase/supabase-js';
import { supabase, supabaseConfigured } from './src/lib/supabase';

const C = {
  bg: '#101114', panel: '#1A1D23', raised: '#252A32', lime: '#B8F36B',
  white: '#F7F8FA', muted: '#9CA4B2', line: '#303640', danger: '#FF7777',
};
type Tab = 'Home' | 'Search' | 'Upload' | 'Alerts' | 'Me';
type Profile = { id: string; username: string; full_name?: string | null; bio?: string | null };
type Post = {
  id: string; user_id: string; caption: string; media_path: string; media_type: string;
  created_at?: string; profiles?: { username?: string } | null;
  likes?: { count: number }[]; comments?: { count: number }[];
  liked?: boolean;
};
type Person = Profile;

const mediaUrl = (path: string) => {
  const { data } = supabase.storage.from('post-media').getPublicUrl(path);
  return data.publicUrl;
};
const shortName = (s?: string | null) => (s?.trim()?.[0] || '?').toUpperCase();

function Avatar({ label, size = 44 }: { label?: string | null; size?: number }) {
  return <View style={[styles.avatar, { width: size, height: size, borderRadius: size / 2 }]}>
    <Text style={{ color: C.lime, fontSize: size * .38, fontWeight: '800' }}>{shortName(label)}</Text>
  </View>;
}
function PrimaryButton({ title, onPress, disabled }: { title: string; onPress: () => void; disabled?: boolean }) {
  return <Pressable disabled={disabled} onPress={onPress} style={[styles.primaryButton, disabled && { opacity: .55 }]}>
    <Text style={styles.primaryText}>{title}</Text>
  </Pressable>;
}
function VideoPost({ uri }: { uri: string }) {
  const player = useVideoPlayer(uri, p => { p.loop = false; });
  return <VideoView player={player} style={styles.postMedia} nativeControls contentFit="contain" />;
}

export default function App() {
  const [session, setSession] = useState<Session | null>(null);
  const [booting, setBooting] = useState(true);
  const [tab, setTab] = useState<Tab>('Home');
  const [posts, setPosts] = useState<Post[]>([]);
  const [people, setPeople] = useState<Person[]>([]);
  const [notifications, setNotifications] = useState<any[]>([]);
  const [profile, setProfile] = useState<Profile | null>(null);
  const [refreshing, setRefreshing] = useState(false);
  const [busy, setBusy] = useState(false);
  const [commentPost, setCommentPost] = useState<Post | null>(null);
  const [commentText, setCommentText] = useState('');
  const [query, setQuery] = useState('');
  const [fullName, setFullName] = useState('');
  const [bio, setBio] = useState('');
  const [stats, setStats] = useState({ posts: 0, followers: 0, following: 0 });

  const user = session?.user ?? null;

  useEffect(() => {
    if (!supabaseConfigured) { setBooting(false); return; }
    supabase.auth.getSession().then(({ data }) => {
      setSession(data.session);
      setBooting(false);
    });
    const { data: listener } = supabase.auth.onAuthStateChange((_event, next) => {
      setSession(next);
      if (!next) { setPosts([]); setProfile(null); }
    });
    return () => listener.subscription.unsubscribe();
  }, []);

  useEffect(() => {
    if (user) {
      loadProfile(user);
      if (tab === 'Home') loadFeed(false);
      if (tab === 'Me') { loadFeed(true); loadStats(user.id); }
      if (tab === 'Alerts') loadNotifications();
    }
  }, [user?.id, tab]);

  async function loadProfile(u: User) {
    const { data, error } = await supabase.from('profiles').select('id,username,full_name,bio').eq('id', u.id).maybeSingle();
    if (error) { console.warn(error.message); return; }
    if (data) {
      setProfile(data as Profile);
      setFullName(data.full_name || '');
      setBio(data.bio || '');
    }
  }
  async function loadFeed(ownOnly: boolean) {
    let q = supabase.from('posts')
      .select('*,profiles(username),likes(count),comments(count)')
      .order('created_at', { ascending: false }).limit(50);
    if (ownOnly && user) q = q.eq('user_id', user.id);
    const { data, error } = await q;
    if (error) { Alert.alert('Could not load posts', error.message); return; }
    const ids = (data || []).map(p => p.id);
    let liked = new Set<string>();
    if (user && ids.length) {
      const { data: likes } = await supabase.from('likes').select('post_id').eq('user_id', user.id).in('post_id', ids);
      liked = new Set((likes || []).map(x => x.post_id));
    }
    setPosts((data || []).map(p => ({ ...p, liked: liked.has(p.id) })) as Post[]);
  }
  async function loadStats(id: string) {
    const [p, f1, f2] = await Promise.all([
      supabase.from('posts').select('id', { count: 'exact', head: true }).eq('user_id', id),
      supabase.from('follows').select('follower_id', { count: 'exact', head: true }).eq('following_id', id),
      supabase.from('follows').select('following_id', { count: 'exact', head: true }).eq('follower_id', id),
    ]);
    setStats({ posts: p.count || 0, followers: f1.count || 0, following: f2.count || 0 });
  }
  async function loadNotifications() {
    const { data, error } = await supabase.from('notifications').select('*').order('created_at', { ascending: false }).limit(50);
    if (error) Alert.alert('Notifications', error.message);
    else setNotifications(data || []);
  }
  async function refresh() {
    setRefreshing(true);
    if (tab === 'Me' && user) { await loadFeed(true); await loadStats(user.id); }
    else if (tab === 'Alerts') await loadNotifications();
    else await loadFeed(false);
    setRefreshing(false);
  }
  async function toggleLike(post: Post) {
    if (!user) return;
    const wasLiked = Boolean(post.liked);
    setPosts(old => old.map(p => p.id === post.id ? { ...p, liked: !wasLiked } : p));
    const result = wasLiked
      ? await supabase.from('likes').delete().eq('post_id', post.id).eq('user_id', user.id)
      : await supabase.from('likes').insert({ post_id: post.id, user_id: user.id });
    if (result.error) { Alert.alert('Like failed', result.error.message); await loadFeed(tab === 'Me'); }
    else setPosts(old => old.map(p => p.id === post.id ? { ...p, likes: [{ count: Math.max(0, (p.likes?.[0]?.count || 0) + (wasLiked ? -1 : 1)) }] } : p));
  }
  async function sendComment() {
    if (!user || !commentPost || !commentText.trim()) return;
    const { error } = await supabase.from('comments').insert({
      post_id: commentPost.id, user_id: user.id, body: commentText.trim(),
    });
    if (error) Alert.alert('Comment failed', error.message);
    else {
      setCommentText(''); setCommentPost(null);
      Alert.alert('Comment posted', 'Your comment was added.');
      await loadFeed(tab === 'Me');
    }
  }
  async function follow(id: string) {
    if (!user || id === user.id) return;
    const { error } = await supabase.from('follows').insert({ follower_id: user.id, following_id: id });
    if (error && !error.message.toLowerCase().includes('duplicate')) Alert.alert('Follow failed', error.message);
    else Alert.alert('Following', 'You are now following this account.');
  }
  async function deletePost(id: string) {
    Alert.alert('Delete post?', 'This action cannot be undone.', [
      { text: 'Cancel', style: 'cancel' },
      { text: 'Delete', style: 'destructive', onPress: async () => {
        const { error } = await supabase.from('posts').delete().eq('id', id).eq('user_id', user?.id);
        if (error) Alert.alert('Delete failed', error.message);
        else await loadFeed(tab === 'Me');
      }},
    ]);
  }
  async function searchPeople() {
    if (!query.trim()) return;
    const { data, error } = await supabase.from('profiles')
      .select('id,username,full_name,bio').ilike('username', `%${query.trim()}%`).limit(40);
    if (error) Alert.alert('Search failed', error.message);
    else setPeople((data || []) as Person[]);
  }
  async function saveProfile() {
    if (!user) return;
    setBusy(true);
    const { error } = await supabase.from('profiles').update({
      full_name: fullName.trim(), bio: bio.trim(),
    }).eq('id', user.id);
    setBusy(false);
    if (error) Alert.alert('Profile update failed', error.message);
    else { await loadProfile(user); Alert.alert('Saved', 'Your profile was updated.'); }
  }
  async function uploadPost() {
    if (!user) return;
    const permission = await ImagePicker.requestMediaLibraryPermissionsAsync();
    if (!permission.granted) { Alert.alert('Permission needed', 'Allow photo library access to upload media.'); return; }
    const result = await ImagePicker.launchImageLibraryAsync({
      mediaTypes: ['images', 'videos'], allowsEditing: false, quality: .88,
      videoMaxDuration: 90,
    });
    if (result.canceled || !result.assets?.[0]) return;
    const asset = result.assets[0];
    setBusy(true);
    try {
      const response = await fetch(asset.uri);
      const blob = await response.blob();
      const isVideo = asset.type === 'video';
      const ext = isVideo ? 'mp4' : (asset.mimeType?.split('/')[1] || 'jpg');
      const path = `${user.id}/${Date.now()}-${Math.random().toString(36).slice(2)}.${ext}`;
      const { error: storageError } = await supabase.storage.from('post-media').upload(path, blob, {
        contentType: asset.mimeType || (isVideo ? 'video/mp4' : 'image/jpeg'), upsert: false,
      });
      if (storageError) throw storageError;
      const { error: postError } = await supabase.from('posts').insert({
        user_id: user.id, caption: '', media_path: path, media_type: isVideo ? 'video' : 'image',
      });
      if (postError) throw postError;
      Alert.alert('Uploaded', 'Your post is now on the feed.');
      setTab('Home'); await loadFeed(false);
    } catch (e: any) {
      Alert.alert('Upload failed', e?.message || 'Please try again.');
    } finally { setBusy(false); }
  }
  async function signOut() {
    const { error } = await supabase.auth.signOut();
    if (error) Alert.alert('Sign out failed', error.message);
    setTab('Home');
  }

  if (booting) return <Center><ActivityIndicator color={C.lime} size="large" /></Center>;
  if (!supabaseConfigured) return <SetupScreen />;
  if (!session) return <AuthScreen />;
  return <View style={styles.screen}>
    <ExpoStatusBar style="light" />
    <View style={styles.header}>
      <Text style={styles.brand}>PhotoSocial</Text>
      <Pressable onPress={() => setTab('Alerts')} style={styles.headerIcon}>
        <Ionicons name="notifications-outline" size={23} color={C.white} />
      </Pressable>
    </View>
    <View style={styles.body}>
      {tab === 'Home' && <FeedScreen posts={posts} refreshing={refreshing} onRefresh={refresh}
        onLike={toggleLike} onComment={setCommentPost} onFollow={follow} onDelete={deletePost} />}
      {tab === 'Search' && <SearchScreen query={query} setQuery={setQuery} results={people}
        onSearch={searchPeople} onFollow={follow} currentId={user.id} />}
      {tab === 'Alerts' && <AlertsScreen items={notifications} refreshing={refreshing} onRefresh={refresh} />}
      {tab === 'Me' && <ProfileScreen profile={profile} email={user.email || ''} posts={posts}
        stats={stats} fullName={fullName} setFullName={setFullName} bio={bio} setBio={setBio}
        onSave={saveProfile} onSignOut={signOut} refreshing={refreshing} onRefresh={refresh} />}
    </View>
    <View style={styles.tabBar}>
      {([
        ['Home', 'home-outline', 'home'], ['Search', 'search-outline', 'search'],
        ['Upload', 'add-circle-outline', 'add-circle'], ['Alerts', 'heart-outline', 'heart'],
        ['Me', 'person-outline', 'person'],
      ] as const).map(([label, outline, filled]) => {
        const active = tab === label;
        return <Pressable key={label} onPress={() => label === 'Upload' ? uploadPost() : setTab(label)}
          style={styles.tabItem}>
          <Ionicons name={(active ? filled : outline) as any} size={23} color={active ? C.lime : C.muted} />
          <Text style={[styles.tabLabel, active && { color: C.lime }]}>{label}</Text>
        </Pressable>;
      })}
    </View>
    {busy && <View style={styles.busy}><ActivityIndicator color={C.lime} /><Text style={styles.muted}>Working…</Text></View>}
    <Modal visible={Boolean(commentPost)} transparent animationType="fade" onRequestClose={() => setCommentPost(null)}>
      <KeyboardAvoidingView behavior={Platform.OS === 'ios' ? 'padding' : undefined} style={styles.modalBackdrop}>
        <View style={styles.commentSheet}>
          <Text style={styles.sectionTitle}>Write a comment</Text>
          <TextInput value={commentText} onChangeText={setCommentText} placeholder="Add to the conversation…"
            placeholderTextColor={C.muted} style={styles.input} multiline />
          <View style={styles.row}>
            <Pressable onPress={() => setCommentPost(null)} style={styles.secondaryButton}><Text style={styles.secondaryText}>Cancel</Text></Pressable>
            <PrimaryButton title="Post comment" onPress={sendComment} />
          </View>
        </View>
      </KeyboardAvoidingView>
    </Modal>
  </View>;
}

function Center({ children }: { children: React.ReactNode }) {
  return <View style={styles.center}>{children}</View>;
}
function SetupScreen() {
  return <Center><Text style={styles.brand}>PhotoSocial</Text>
    <Text style={styles.muted}>Supabase is not configured yet.</Text>
    <Text style={styles.muted}>Add EXPO_PUBLIC_SUPABASE_URL and EXPO_PUBLIC_SUPABASE_ANON_KEY to your environment.</Text>
  </Center>;
}
function AuthScreen() {
  const [create, setCreate] = useState(false);
  const [name, setName] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [busy, setBusy] = useState(false);
  async function submit() {
    if (!email.trim() || password.length < 6 || (create && name.trim().length < 3)) {
      Alert.alert('Check your details', 'Enter a valid email, password (6+ characters), and username (3+ characters) when creating an account.');
      return;
    }
    setBusy(true);
    try {
      if (create) {
        const { data, error } = await supabase.auth.signUp({
          email: email.trim(), password,
          options: { data: { username: name.trim(), full_name: name.trim() } },
        });
        if (error) throw error;
        if (!data.session) Alert.alert('Account created', 'Check your email to confirm your account, then sign in.');
      } else {
        const { error } = await supabase.auth.signInWithPassword({ email: email.trim(), password });
        if (error) throw error;
      }
    } catch (e: any) { Alert.alert('Authentication failed', e?.message || 'Please try again.'); }
    finally { setBusy(false); }
  }
  return <View style={styles.auth}>
    <Text style={styles.brandLarge}>PhotoSocial</Text>
    <Text style={styles.muted}>Share moments. Find your people.</Text>
    <Text style={styles.sectionTitle}>{create ? 'Create your account' : 'Welcome back'}</Text>
    {create && <Field label="Username" value={name} onChangeText={setName} />}
    <Field label="Email address" value={email} onChangeText={setEmail} keyboardType="email-address" />
    <Field label="Password" value={password} onChangeText={setPassword} secureTextEntry />
    <PrimaryButton title={busy ? 'Please wait…' : create ? 'Create account' : 'Sign in'} onPress={submit} disabled={busy} />
    <Pressable onPress={() => setCreate(!create)} style={styles.switchAuth}>
      <Text style={styles.lime}>{create ? 'Already have an account? Sign in' : 'New here? Create an account'}</Text>
    </Pressable>
  </View>;
}
function Field(props: any) {
  return <View style={styles.field}><Text style={styles.fieldLabel}>{props.label}</Text>
    <TextInput {...props} placeholder={props.label} placeholderTextColor={C.muted}
      autoCapitalize="none" style={styles.input} /></View>;
}
function FeedScreen({ posts, refreshing, onRefresh, onLike, onComment, onFollow, onDelete }: any) {
  return <FlatList data={posts} keyExtractor={(p: Post) => p.id}
    contentContainerStyle={styles.feedList} refreshControl={<RefreshControl refreshing={refreshing} onRefresh={onRefresh} tintColor={C.lime} />}
    ListHeaderComponent={<View style={styles.feedHeading}><Text style={styles.sectionTitle}>Your feed</Text><Text style={styles.muted}>Photos and videos from the community</Text></View>}
    ListEmptyComponent={<Center><Ionicons name="images-outline" size={48} color={C.lime} /><Text style={styles.sectionTitle}>Your feed is quiet</Text><Text style={styles.muted}>Share a photo to get things started.</Text></Center>}
    renderItem={({ item }: { item: Post }) => <View style={styles.postCard}>
      <View style={styles.postHeader}><Avatar label={item.profiles?.username} />
        <View style={{ flex: 1, marginLeft: 11 }}><Text style={styles.username}>@{item.profiles?.username || 'user'}</Text><Text style={styles.tinyMuted}>Community post</Text></View>
        {item.user_id === supabase.auth.getUser ? null : null}
        <Pressable onPress={() => item.user_id === (supabase.auth.getSession as any).user?.id ? onDelete(item.id) : onFollow(item.user_id)}>
          <Text style={styles.lime}>{item.user_id ? '•••' : ''}</Text>
        </Pressable>
      </View>
      {item.media_type === 'video' ? <VideoPost uri={mediaUrl(item.media_path)} /> :
        <Image source={{ uri: mediaUrl(item.media_path) }} style={styles.postMedia} resizeMode="cover" />}
      {!!item.caption && <Text style={styles.caption}>{item.caption}</Text>}
      <View style={styles.actions}>
        <Pressable style={styles.action} onPress={() => onLike(item)}>
          <Ionicons name={item.liked ? 'heart' : 'heart-outline'} size={22} color={item.liked ? '#FF657A' : C.lime} />
          <Text style={styles.actionText}>{item.likes?.[0]?.count || 0}</Text>
        </Pressable>
        <Pressable style={styles.action} onPress={() => onComment(item)}>
          <Ionicons name="chatbubble-outline" size={21} color={C.muted} />
          <Text style={styles.actionText}>{item.comments?.[0]?.count || 0}</Text>
        </Pressable>
        {item.user_id === (globalThis as any).__currentUserId && <Pressable onPress={() => onDelete(item.id)}><Ionicons name="trash-outline" size={20} color={C.muted} /></Pressable>}
      </View>
    </View>} />;
}
function SearchScreen({ query, setQuery, results, onSearch, onFollow, currentId }: any) {
  return <View style={styles.page}>
    <Text style={styles.sectionTitle}>Discover people</Text>
    <View style={styles.searchRow}><TextInput value={query} onChangeText={setQuery} placeholder="Search username"
      placeholderTextColor={C.muted} style={[styles.input, { flex: 1 }]} />
      <Pressable style={styles.searchButton} onPress={onSearch}><Ionicons name="search" size={22} color={C.bg} /></Pressable>
    </View>
    <FlatList data={results} keyExtractor={(p: Person) => p.id} renderItem={({ item }: any) =>
      <View style={styles.personRow}><Avatar label={item.username} /><View style={{ flex: 1, marginLeft: 12 }}>
        <Text style={styles.username}>@{item.username}</Text><Text style={styles.tinyMuted}>{item.full_name || item.bio || ''}</Text>
      </View>{item.id !== currentId && <Pressable onPress={() => onFollow(item.id)} style={styles.followButton}><Text style={styles.lime}>Follow</Text></Pressable>}</View>}
    ListEmptyComponent={<Text style={styles.muted}>Search by username to find people.</Text>} />;
  </View>;
}
function AlertsScreen({ items, refreshing, onRefresh }: any) {
  return <FlatList data={items} keyExtractor={(n: any, i: number) => String(n.id || i)}
    contentContainerStyle={styles.page} refreshControl={<RefreshControl refreshing={refreshing} onRefresh={onRefresh} tintColor={C.lime} />}
    ListHeaderComponent={<Text style={styles.sectionTitle}>Notifications</Text>}
    ListEmptyComponent={<Text style={styles.muted}>No notifications yet.</Text>}
    renderItem={({ item }: any) => <View style={styles.noticeRow}><Ionicons name="notifications-outline" size={21} color={C.lime} />
      <View style={{ marginLeft: 12, flex: 1 }}><Text style={styles.bodyText}>{item.kind || 'Activity'}</Text>
        <Text style={styles.tinyMuted}>{String(item.created_at || '').replace('T', ' ').slice(0, 16)}</Text></View>
    </View>} />;
}
function ProfileScreen({ profile, email, posts, stats, fullName, setFullName, bio, setBio, onSave, onSignOut, refreshing, onRefresh }: any) {
  return <ScrollView contentContainerStyle={styles.profilePage} refreshControl={<RefreshControl refreshing={refreshing} onRefresh={onRefresh} tintColor={C.lime} />}>
    <Avatar label={profile?.username} size={94} />
    <Text style={styles.profileName}>@{profile?.username || email.split('@')[0]}</Text>
    <Text style={styles.muted}>{email}</Text>
    {!!profile?.bio && <Text style={styles.bioText}>{profile.bio}</Text>}
    <View style={styles.stats}>
      <Stat value={stats.posts} label="Posts" /><Stat value={stats.followers} label="Followers" /><Stat value={stats.following} label="Following" />
    </View>
    <View style={styles.editCard}><Text style={styles.sectionTitle}>Edit profile</Text>
      <Field label="Display name" value={fullName} onChangeText={setFullName} />
      <Field label="Bio" value={bio} onChangeText={setBio} />
      <PrimaryButton title="Save profile" onPress={onSave} />
    </View>
    <Text style={[styles.sectionTitle, { alignSelf: 'flex-start', marginTop: 22 }]}>Your posts</Text>
    <View style={styles.grid}>{posts.map((p: Post) => <Image key={p.id} source={{ uri: mediaUrl(p.media_path) }} style={styles.gridImage} />)}</View>
    <Pressable onPress={onSignOut} style={styles.signOut}><Text style={{ color: C.danger, fontWeight: '700' }}>Sign out</Text></Pressable>
  </ScrollView>;
}
function Stat({ value, label }: { value: number; label: string }) {
  return <View style={styles.stat}><Text style={styles.statValue}>{value}</Text><Text style={styles.tinyMuted}>{label}</Text></View>;
}
const styles = StyleSheet.create({
  screen: { flex: 1, backgroundColor: C.bg, paddingTop: Platform.OS === 'android' ? StatusBar.currentHeight : 0 },
  center: { flex: 1, alignItems: 'center', justifyContent: 'center', backgroundColor: C.bg, padding: 28, gap: 12 },
  header: { height: 58, paddingHorizontal: 20, flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between' },
  brand: { color: C.white, fontSize: 24, fontWeight: '900', letterSpacing: -.6 },
  brandLarge: { color: C.white, fontSize: 36, fontWeight: '900', marginBottom: 8 },
  headerIcon: { width: 42, height: 42, borderRadius: 21, backgroundColor: C.panel, alignItems: 'center', justifyContent: 'center' },
  body: { flex: 1 },
  tabBar: { height: 66, backgroundColor: C.panel, borderTopWidth: 1, borderTopColor: C.line, flexDirection: 'row', alignItems: 'center', justifyContent: 'space-around', paddingBottom: 5 },
  tabItem: { flex: 1, alignItems: 'center', justifyContent: 'center', gap: 3, minHeight: 54 },
  tabLabel: { color: C.muted, fontSize: 10, fontWeight: '600' },
  feedList: { paddingHorizontal: 14, paddingBottom: 18 },
  feedHeading: { paddingTop: 8, paddingBottom: 16 },
  sectionTitle: { color: C.white, fontSize: 22, fontWeight: '800', marginBottom: 5 },
  muted: { color: C.muted, fontSize: 13, lineHeight: 19 },
  tinyMuted: { color: C.muted, fontSize: 11 },
  postCard: { backgroundColor: C.panel, borderRadius: 20, overflow: 'hidden', marginBottom: 16, borderWidth: 1, borderColor: '#242830' },
  postHeader: { padding: 13, flexDirection: 'row', alignItems: 'center' },
  avatar: { backgroundColor: C.raised, alignItems: 'center', justifyContent: 'center', borderWidth: 1, borderColor: '#3A414B' },
  username: { color: C.white, fontWeight: '800', fontSize: 14 },
  postMedia: { width: '100%', height: 340, backgroundColor: C.raised },
  caption: { color: C.white, fontSize: 14, paddingHorizontal: 15, paddingTop: 12 },
  actions: { flexDirection: 'row', alignItems: 'center', paddingHorizontal: 9, paddingVertical: 5, gap: 20 },
  action: { flexDirection: 'row', alignItems: 'center', gap: 7, minHeight: 44, paddingHorizontal: 7 },
  actionText: { color: C.white, fontSize: 13, fontWeight: '600' },
  page: { flex: 1, padding: 18 },
  searchRow: { flexDirection: 'row', alignItems: 'center', gap: 8, marginVertical: 14 },
  searchButton: { width: 50, height: 50, borderRadius: 15, backgroundColor: C.lime, alignItems: 'center', justifyContent: 'center' },
  personRow: { flexDirection: 'row', alignItems: 'center', paddingVertical: 12, borderBottomWidth: 1, borderBottomColor: C.line },
  followButton: { paddingHorizontal: 14, paddingVertical: 9, borderRadius: 12, backgroundColor: C.raised },
  noticeRow: { flexDirection: 'row', alignItems: 'center', paddingVertical: 16, borderBottomWidth: 1, borderBottomColor: C.line },
  bodyText: { color: C.white, fontSize: 14 },
  profilePage: { alignItems: 'center', padding: 18, paddingBottom: 35 },
  profileName: { color: C.white, fontSize: 22, fontWeight: '900', marginTop: 10 },
  bioText: { color: C.white, marginTop: 10, textAlign: 'center' },
  stats: { flexDirection: 'row', width: '100%', justifyContent: 'space-around', paddingVertical: 22, marginVertical: 8, borderTopWidth: 1, borderBottomWidth: 1, borderColor: C.line },
  stat: { alignItems: 'center', gap: 3 },
  statValue: { color: C.white, fontWeight: '900', fontSize: 21 },
  editCard: { width: '100%', padding: 14, borderRadius: 18, backgroundColor: C.panel },
  grid: { width: '100%', flexDirection: 'row', flexWrap: 'wrap', marginTop: 8 },
  gridImage: { width: '32.8%', aspectRatio: 1, margin: '.25%', backgroundColor: C.raised },
  signOut: { marginTop: 20, padding: 15 },
  auth: { flex: 1, backgroundColor: C.bg, justifyContent: 'center', padding: 25, gap: 14 },
  field: { width: '100%', marginBottom: 10 },
  fieldLabel: { color: C.muted, fontSize: 12, fontWeight: '700', marginBottom: 6 },
  input: { minHeight: 50, backgroundColor: C.panel, borderColor: C.line, borderWidth: 1, borderRadius: 13, color: C.white, paddingHorizontal: 14, paddingVertical: 12, fontSize: 14 },
  primaryButton: { minHeight: 50, borderRadius: 14, backgroundColor: C.lime, alignItems: 'center', justifyContent: 'center', paddingHorizontal: 16 },
  primaryText: { color: C.bg, fontSize: 14, fontWeight: '900' },
  switchAuth: { minHeight: 46, alignItems: 'center', justifyContent: 'center' },
  lime: { color: C.lime, fontWeight: '800' },
  busy: { position: 'absolute', top: 65, alignSelf: 'center', flexDirection: 'row', gap: 10, backgroundColor: C.raised, padding: 12, borderRadius: 14 },
  modalBackdrop: { flex: 1, backgroundColor: '#000B', justifyContent: 'center', padding: 20 },
  commentSheet: { backgroundColor: C.panel, padding: 18, borderRadius: 20, gap: 14 },
  row: { flexDirection: 'row', alignItems: 'center', justifyContent: 'flex-end', gap: 10 },
  secondaryButton: { minHeight: 48, justifyContent: 'center', paddingHorizontal: 14 },
  secondaryText: { color: C.muted, fontWeight: '700' },
});
