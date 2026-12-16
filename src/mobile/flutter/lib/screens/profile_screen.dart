import 'package:flutter/material.dart';
import 'package:image_picker/image_picker.dart';
import '../core/api_client.dart';
import '../models/finsync_models.dart';

class ProfileScreen extends StatefulWidget {
  const ProfileScreen({
    super.key,
    required this.api,
    required this.onSignOut,
  });

  final FinSyncApiClient api;
  final VoidCallback onSignOut;

  @override
  State<ProfileScreen> createState() => _ProfileScreenState();
}

class _ProfileScreenState extends State<ProfileScreen> {
  final _nameController = TextEditingController();
  final _phoneController = TextEditingController();
  final _currentPwController = TextEditingController();
  final _newPwController = TextEditingController();
  final _picker = ImagePicker();

  String _currency = 'VND';
  UserProfile? _profile;
  bool _busy = false;
  String? _status;
  String? _error;

  @override
  void initState() {
    super.initState();
    _load();
  }

  @override
  void dispose() {
    _nameController.dispose();
    _phoneController.dispose();
    _currentPwController.dispose();
    _newPwController.dispose();
    super.dispose();
  }

  Future<void> _load() async {
    setState(() {
      _busy = true;
      _error = null;
    });
    try {
      final profile = await widget.api.getMyProfile();
      if (!mounted) return;
      _nameController.text = profile.displayName;
      _phoneController.text = profile.phoneNumber ?? '';
      setState(() {
        _profile = profile;
        _currency = profile.defaultCurrency;
        _busy = false;
      });
    } catch (e) {
      if (!mounted) return;
      setState(() {
        _busy = false;
        _error = e.toString();
      });
    }
  }

  Future<void> _saveProfile() async {
    setState(() {
      _busy = true;
      _status = null;
      _error = null;
    });
    try {
      final updated = await widget.api.updateMyProfile(
        displayName: _nameController.text,
        phoneNumber: _phoneController.text,
        defaultCurrency: _currency,
      );
      if (!mounted) return;
      setState(() {
        _profile = updated;
        _busy = false;
        _status = 'Profile updated.';
      });
    } catch (e) {
      if (!mounted) return;
      setState(() {
        _busy = false;
        _error = e.toString();
      });
    }
  }

  Future<void> _pickAndUploadAvatar() async {
    final file = await _picker.pickImage(source: ImageSource.gallery);
    if (file == null) return;
    final bytes = await file.readAsBytes();
    if (bytes.length > 5 * 1024 * 1024) {
      setState(() => _error = 'Avatar exceeds 5MB limit.');
      return;
    }
    setState(() => _busy = true);
    try {
      final updated = await widget.api.uploadAvatar(bytes, file.name);
      if (!mounted) return;
      setState(() {
        _profile = updated;
        _busy = false;
        _status = 'Avatar uploaded.';
      });
    } catch (e) {
      if (!mounted) return;
      setState(() {
        _busy = false;
        _error = e.toString();
      });
    }
  }

  Future<void> _changePassword() async {
    setState(() {
      _busy = true;
      _status = null;
      _error = null;
    });
    try {
      await widget.api.changePassword(_currentPwController.text, _newPwController.text);
      _currentPwController.clear();
      _newPwController.clear();
      if (!mounted) return;
      setState(() {
        _busy = false;
        _status = 'Password changed cleanly.';
      });
    } catch (e) {
      if (!mounted) return;
      setState(() {
        _busy = false;
        _error = e.toString();
      });
    }
  }

  @override
  Widget build(BuildContext context) {
    return ListView(
      padding: const EdgeInsets.all(16),
      children: [
        if (_busy) const LinearProgressIndicator(),
        if (_status != null) Text(_status!, style: const TextStyle(color: Color(0xFF146653))),
        if (_error != null) Text(_error!, style: const TextStyle(color: Color(0xFF983861))),
        Card(
          child: Padding(
            padding: const EdgeInsets.all(16),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.stretch,
              children: [
                Text(_profile?.email ?? '', style: const TextStyle(color: Color(0xFF625D75))),
                const SizedBox(height: 8),
                OutlinedButton.icon(
                  onPressed: _busy ? null : _pickAndUploadAvatar,
                  icon: const Icon(Icons.photo_camera_outlined),
                  label: const Text('Upload Avatar (JPEG/PNG <= 5MB)'),
                ),
                const SizedBox(height: 8),
                TextField(
                  controller: _nameController,
                  decoration: const InputDecoration(labelText: 'Display Name'),
                ),
                TextField(
                  controller: _phoneController,
                  decoration: const InputDecoration(labelText: 'Phone Number'),
                ),
                const SizedBox(height: 8),
                DropdownButtonFormField<String>(
                  value: _currency,
                  decoration: const InputDecoration(labelText: 'Default Currency'),
                  items: const [
                    DropdownMenuItem(value: 'VND', child: Text('VND')),
                    DropdownMenuItem(value: 'USD', child: Text('USD')),
                  ],
                  onChanged: (v) => setState(() => _currency = v ?? 'VND'),
                ),
                const SizedBox(height: 12),
                FilledButton(
                  onPressed: _busy ? null : _saveProfile,
                  child: const Text('Save Changes'),
                ),
              ],
            ),
          ),
        ),
        const SizedBox(height: 16),
        Card(
          child: Padding(
            padding: const EdgeInsets.all(16),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.stretch,
              children: [
                const Text('Security — Change Password', style: TextStyle(fontWeight: FontWeight.bold)),
                TextField(
                  controller: _currentPwController,
                  obscureText: true,
                  decoration: const InputDecoration(labelText: 'Current Password'),
                ),
                TextField(
                  controller: _newPwController,
                  obscureText: true,
                  decoration: const InputDecoration(labelText: 'New Password'),
                ),
                const SizedBox(height: 10),
                OutlinedButton(
                  onPressed: _busy ? null : _changePassword,
                  child: const Text('Update Password'),
                ),
              ],
            ),
          ),
        ),
        const SizedBox(height: 16),
        OutlinedButton(
          onPressed: widget.onSignOut,
          child: const Text('Sign Out'),
        ),
      ],
    );
  }
}
