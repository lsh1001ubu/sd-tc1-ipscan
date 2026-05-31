import os
import re
import subprocess
import ipaddress
from flask import Flask, request, jsonify

app = Flask(__name__)

# Regular expression to match standard hostname/domain strings securely
DOMAIN_REGEX = re.compile(r'^([a-zA-Z0-9]([a-zA-Z0-9\-]{0,61}[a-zA-Z0-9])?\.)+[a-zA-Z]{2,18}$')

def validate_target(target):
    if not target:
        return False
    target = target.strip()
    # Check if valid IP Address (v4 or v6)
    try:
        ipaddress.ip_address(target)
        return True
    except ValueError:
        pass
    
    # Check if valid domain
    if DOMAIN_REGEX.match(target):
        return True
        
    return False

@app.route('/execute', methods=['GET'])
def execute_command():
    cmd_type = request.args.get('type')
    target = request.args.get('target')

    if not cmd_type or not target:
        return jsonify({"error": "Missing parameter 'type' or 'target'"}), 400

    target = target.strip()
    if not validate_target(target):
        return jsonify({"error": "Invalid target. Must be a valid IP or domain."}), 400

    # Build command list to avoid shell execution
    if cmd_type == 'ping':
        cmd = ['ping', '-c', '4', '-W', '2', target]
    elif cmd_type == 'traceroute':
        # Limit to 15 hops and 1 probe per hop to execute fast
        cmd = ['traceroute', '-m', '15', '-q', '1', target]
    elif cmd_type == 'whois':
        cmd = ['whois', target]
    elif cmd_type == 'nmap':
        # Fast nmap scan with script and version detection on top 100 ports, bypassing ping discovery (-Pn)
        cmd = ['nmap', '-Pn', '-sC', '-sV', '-F', target]
    else:
        return jsonify({"error": f"Unsupported command type '{cmd_type}'"}), 400

    try:
        # Run command with dynamic timeout (nmap gets 300s / 5 min, others 30s)
        timeout_val = 600 if cmd_type == 'nmap' else 30
        result = subprocess.run(cmd, stdout=subprocess.PIPE, stderr=subprocess.PIPE, text=True, timeout=timeout_val)
        
        output = result.stdout
        error_output = result.stderr
        
        return jsonify({
            "status": "success" if result.returncode == 0 else "failed",
            "exit_code": result.returncode,
            "stdout": output,
            "stderr": error_output,
            "error": error_output if error_output.strip() else (output if result.returncode != 0 else None)
        })
    except subprocess.TimeoutExpired:
        return jsonify({
            "status": "failed",
            "error": f"Command timeout expired ({timeout_val} seconds limit reached)"
        }), 504
    except Exception as e:
        return jsonify({
            "status": "failed",
            "error": str(e)
        }), 500

if __name__ == '__main__':
    # Listen on all interfaces
    app.run(host='0.0.0.0', port=5000)
